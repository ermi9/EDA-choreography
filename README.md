# EDA Choreography Engine

This repository is the runtime half of my thesis. I am building a **decentralized
choreography engine** for event-driven microservices. A workflow is drawn as a BPMN diagram,
translated once into an internal plan, and then executed over Kafka **with no central
orchestrator**. Each participant does its step, decides where the work goes next, and hands it on.

A *participant* is a service together with its *driver*, the part of this engine that does the
choreography work for it. [The driver](#the-driver) says what that means for the claim above, and
what I will change.

The other half is a service discovery platform (`microservice-discovery-k8s`). I treat it as a
black box: the engine only consumes its `service-events` Kafka stream through its own DTO, and
never imports discovery code.

## The problem

In an *orchestrated* workflow, one central component calls every service in turn. It knows the
whole state, and it can undo things when a step fails. It is also a bottleneck and a single
point of failure, and every service is coupled to it.

In a *choreographed* workflow, there is no such component. Services react to messages and
publish new ones. This scales and decouples well, but it raises a hard question: **when
something fails halfway, who knows what has to be undone, and in what order?**

The question gets harder with parallelism. When a workflow forks into branches and one branch
fails, the other branches that already succeeded must be undone too. And the steps before
the fork must be undone only after all of them.

## My contribution: fork-aware compensation without a coordinator

Every message carries the **execution trace** of its instance: which steps have run and which
steps triggered them. Because of forks and joins, this trace is a directed acyclic graph, not
a list. When a failure happens, I rebuild the graph from the message alone and undo the
completed steps in **reverse topological order**:

- a step is undone only after everything that came after it has been undone;
- parallel branches have no order among themselves, so they can be undone at the same time;
- the step that failed has nothing to undo.

```mermaid
flowchart LR
    subgraph Forward execution
        A[A: reserve] --> B[B: charge card]
        A --> C[C: book delivery]
        A --> D[D: notify warehouse]
    end
    D -. fails .-> X((failure))
```

```mermaid
flowchart LR
    subgraph "Compensation (derived from the carried trace)"
        direction LR
        S1["stage 1: undo B and C<br/>(any order, in parallel)"] --> S2["stage 2: undo A"]
    end
```

D failed, so it did nothing and has nothing to undo. B and C succeeded on parallel branches,
so they are undone first, in either order. A is undone last, because both B and C depended on it.

## The message is a routing slip

I implement choreography with a variant of the **routing slip** pattern. In the classic
pattern, the message carries the list of steps it still has to visit. Mine carries a pointer
to *where it may go* (the flow) and a record of *where it has been* (the trace). Each participant
works out the next hop from its own result; the driver does this for its service.

```mermaid
classDiagram
    class ChoreographyMessage {
        correlationId : the instance
        flowName : which plan to follow
        input : the request, JSON
        trace : list of TraceEntry
        results : resultRef to JSON result
    }
    class TraceEntry {
        id
        parents : set of ids
        stepId : the service that ran
        outcome : COMPLETED, FAILED, SKIPPED or UNCERTAIN
        resultRef
    }
    ChoreographyMessage "1" o-- "*" TraceEntry
```

Each design choice in the message serves one purpose:

- **The trace travels in full, back to the first step.** Any service can rebuild the instance's history, and
  its compensation order, without a shared store.
- **Results are JSON objects keyed by the entry that produced them.** Conditions can test their
  fields. Parallel branches never overwrite each other, and a join merges branches by taking
  the union of their traces and results.
- **A new entry's parents are the trace's current leaves.** That is the previous step on a
  linear path, and every branch end at a join. The same rule covers every shape.
- **Entry ids are derived from the instance, the step and its parents.** Kafka delivers at
  least once. If a service processes the same message twice, it records the same entry, and
  the duplicate collapses instead of forking the history.

## How a flow runs

Every participant runs the same small loop: consume, do the step, append to the trace, decide the
next hop, publish. The service does the step, and its driver does the rest. There is no
orchestrator in the picture.

```mermaid
sequenceDiagram
    autonumber
    participant T as Trigger
    participant K as Kafka
    participant R as reserve
    participant P as price
    participant X as tax
    T->>K: reserve.in (input, empty trace)
    K->>R: consume
    R->>R: do step, append entry
    R->>K: price.in (trace: reserve)
    K->>P: consume
    P->>P: read reserve's result, do step, append
    P->>K: tax.in (trace: reserve, price)
    K->>X: consume
    X->>X: do step, append
    X->>K: choreography.completed (full trace + results)
```

Every record is keyed by the correlation id, so one instance's messages stay on one partition
and arrive in order. A service commits its input only after the next message is accepted by
the broker. A crash in between causes a redelivery, never a lost hop.

### Forks and joins

A fork publishes the same message to several next steps. A join waits until **every** branch
has arrived. It counts arrivals as a **set of branch ids, not a counter**, because a
redelivered branch would otherwise be counted twice and fire the join early. The join fires
exactly once. A late duplicate is recognized as a duplicate instead of opening a new join.

```mermaid
flowchart LR
    A[A] -->|fork| B[B]
    A -->|fork| C[C]
    A -->|fork| D[D]
    B --> J{{"join: waits for set {B, C, D}"}}
    C --> J
    D --> J
    J --> E[E]
```

### When a branch fails

A failed step inside a fork does not undo anything itself: it cannot see the other branches, so its
failure travels to the join like any other branch end. Before sending it there, the step marks
the fork as failed in Redis. Every step inside a fork checks that mark before it does any work.
If the fork has failed, the step records itself as `SKIPPED` and goes straight to the join, so
another branch stops starting new steps instead of running them only to have them undone.

The join still waits for every branch and then undoes the merged trace in reverse topological
order, so skipping changes how much work is done, never the order it is undone in.

```mermaid
flowchart LR
    F[reserve] -->|fork| C1[charge]
    F -->|fork| K["delivery ✗<br/>marks the fork failed"]
    C1 --> C2["fraud-check<br/>skipped"]
    C2 -.->|straight to the join| J{{ship}}
    K --> J
```

Three rules keep this safe:

- **A step's choice is made once.** Whether a run of a step inside a fork runs or is skipped is
  stored the first time it is asked, keyed by the entry it would record. A redelivered message
  repeats that choice, so a step that may already have done its work is never skipped and
  forgotten.
- **A branch is known by its first step after the fork**, not by its last entry. One branch can
  reach the join more than once, ending differently each time after a redelivery, and still
  counts once. Copies that arrive before the join fires are merged; anything a copy adds after
  it fired is undone on its own.
- **A skipped step means the instance is undone**, like a failed one. The mark is set before the
  failure is published, and a failure retried into a success does not unset it, so the join never
  lets a flow carry on without a branch's work.

The mark only saves work. If Redis cannot be reached, the step runs, as it would without it.

How much it saves is measured in [benchmarks/fork-failure.md](benchmarks/fork-failure.md):
with a five-step parallel branch, the steps started after the failure drop from 3 to 0, and the
time from the failure to the instance being compensated from about 3.1 s to under 0.1 s. The
`fork-skip` demo flow shows it on the diagram.

## From diagram to running choreography

Authoring and execution are separated by a stored `.bpmn` file and a flow name.

```mermaid
flowchart LR
    subgraph Browser["Design time (browser)"]
        E["bpmn-js editor<br/>palette = discovery catalog<br/>+ custom service names"]
    end
    subgraph JVM["Translation (once, at load)"]
        S[("flow store<br/>.bpmn by name")]
        P["BpmnPlanner<br/>parses BPMN XML into a PlanModel<br/>validates names against the catalog"]
    end
    subgraph Runtime["Runtime (Kafka)"]
        R["each participant: consume, do step,<br/>evaluate condition on its own result,<br/>resolve target via discovery, publish"]
    end
    D[("discovery<br/>service-events")]
    E -- export XML --> S --> P --> R
    D -. catalog .-> E
    D -. name to topic .-> R
```

1. **Design.** In a `bpmn-js` editor, I draw a workflow from the services discovery knows
   about. I can also add a task whose service does not exist yet, by typing its logical name.
   The editor exports BPMN XML and never executes anything.
2. **Translate.** The planner parses the XML with `camunda-bpmn-model`, a parsing library, not
   the Camunda engine, and builds the plan the runtime executes:
   - tasks become logical service names;
   - exclusive gateways become conditions;
   - parallel gateways become forks and joins.

   Names discovery knows are bound. An unknown name is accepted, and the flow waits for that
   service at run time ("late binding"); a plan that cannot run is rejected.
3. **Run.** A request names a flow, and the participants choreograph it over Kafka. Each one
   evaluates the outgoing conditions against its own result, resolves the next service's
   topic through discovery, and publishes.

## Any service, in any language

A service takes part by implementing four HTTP endpoints and registering with discovery. The
engine's driver takes it up from discovery's stream, reads its Kafka topics for it, and calls it
to do a step or undo one. See [contract/](contract/README.md), and
[sample-services](https://github.com/ermi9/sample-services) for worked examples.

```mermaid
sequenceDiagram
    participant S as your service (HTTP)
    participant D as discovery
    participant E as driver (in the engine)
    S->>D: POST /register
    D-->>E: service-events
    E->>S: GET its OpenAPI document (declares the contract?)
    E->>S: POST /choreography/steps/{step}
    E->>S: POST /choreography/undo/{step}
```

Over HTTP a step can do its work and the answer can still be lost, so nobody knows if the work
was done. After a few tries such a step is recorded as `UNCERTAIN` ("maybe done"): it fails the
run like a failure, and, to be safe, is undone like a completed step, under the same key. A service that remembers keys can undo it whether or not it happened.

## The driver

A service that only speaks HTTP cannot read Kafka, carry a trace or route. The driver does that
for it, so nobody has to write joins and compensation again in their own language.

| The service | Its driver |
|---|---|
| does the step, and undoes it | reads `<service>.in` and `<service>.compensate` |
| remembers the keys it has seen | calls the service with the key of the run, and retries |
| answers `/health` and serves its OpenAPI document | records the step in the trace as completed, failed, uncertain or skipped |
| registers with discovery | picks the next step from the step's own result and the plan, and publishes to it |
| | waits at joins, and works out the undo order from the trace |

**Why this is still choreography.** No driver steers a run from start to finish. Each service has
consumers of its own, which decide only that service's next hop, from the message and the plan.
They hand on through Kafka and never call each other. A run's history travels in its message.

**What it costs today.** One engine process can drive many services, and on the Azure deployment
one drives all the HTTP services. The decisions are decentralized, but that deployment is not:

- if that process stops, all the services it drives stop taking work, and their messages wait in
  Kafka;
- the HTTP services do not route their own messages, their driver does;
- every engine that takes up services takes up all of them. It cannot yet be told which.

Join state and the stored plans are in one Redis, however the drivers are deployed.

```mermaid
flowchart TB
    subgraph now["Now: one driver process for all of them"]
        K1[(Kafka)] <--> D["driver"]
        D -->|HTTP| I1[inventory]
        D -->|HTTP| P1[payment]
        D -->|HTTP| S1[shipping]
        D -->|HTTP| O1[orders]
    end
```

```mermaid
flowchart TB
    subgraph planned["Planned: one driver per service"]
        K2[(Kafka)] <--> DI[driver]
        K2 <--> DP[driver]
        K2 <--> DS[driver]
        K2 <--> DO[driver]
        DI -->|HTTP| I2[inventory]
        DP -->|HTTP| P2[payment]
        DS -->|HTTP| S2[shipping]
        DO -->|HTTP| O2[orders]
    end
```

**What I will change** (planned, not built yet):

1. A setting that names the services a driver takes up. Without it, a driver takes up all of them,
   which stays the easy way to try a service of one's own.
2. One driver beside each service in the deployment. A service and its driver then run as one
   participant, and the engine that serves the editor drives none.
3. A showcase case that stops one driver in the middle of a run. It checks that the other
   participants keep working, and that the run goes on when the driver is back.

## Compared with Temporal

To see what giving up the orchestrator costs and brings, I wrote the same workflows a second time on
[Temporal](https://temporal.io), in [temporal-orchestrated](https://github.com/ermi9/temporal-orchestrated).
Both call the same services, retry and undo in the same way, and are driven by the same load script.

| | This engine | Temporal |
|---|---|---|
| Who decides the next step | the driver of the service that just finished | a worker, from the state the server keeps |
| Where a run's history is | in the message | in the server's database |
| Seeing where a run is now | only that it has not ended yet | ask the server |
| Joins and undo order | I had to build them | ordinary code in the workflow |
| Typical checkout, one at a time | 66 ms | 157 ms |
| Typical checkout, 20 started a second | 43 ms | 1.1 s |

The engine is faster here because a step is handed on with one Kafka message, while an orchestrated
step goes back to the server and its database each time. What Temporal gives for that time is one
place that knows every run, and much less to build and get right.

These are the middle of three rounds on one small machine, with one server and one worker, and
Temporal is made to run on many. In an earlier test on another machine, at 20 runs a second, the engine
was the slower one. The [full results](benchmarks/results/2026-12-28-rounds.md) say what was
measured and how far to trust it.

## Scope

**In scope:**
- composing workflows from registered services;
- using services that are not running yet; the flow waits for them (late binding);
- conditional routing, forks and joins, timeouts;
- fork-aware compensation.

**Out of scope:**
- generating or deploying new service implementations from a diagram;
- partial (N-of-M) joins;
- nested or dynamic forks;
- interrupting a step on another branch that is already running when its fork fails. It finishes and is
  then compensated; only the steps its branch has not started yet are skipped.

## How I build it

I build the engine incrementally and test-first, with a hard boundary inside the code.

```
com.eda.choreography
├── domain/   pure Java: trace graph, compensation order, join, message, step loop
└── infra/    adapters: Kafka, Redis, the discovery stream, HTTP
```

The domain never imports Kafka, Redis, Spring or HTTP, and an ArchUnit test fails the build if
it does. That is what lets me prove the core algorithms with plain unit tests before any broker
exists, and swap infrastructure (an in-memory join store for a Redis one, for example) without
touching the logic. Integration tests run against real Kafka and Redis containers via
Testcontainers.

```bash
mvn test     # unit tests, no Docker
mvn verify   # + container-backed integration tests (*IT), needs Docker
```

Java 17, Spring Boot 4, Spring for Apache Kafka, Testcontainers. This is the same toolchain as
the discovery platform, so both ends of the wire contract are built alike.
