package com.eda.choreography.infra.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import com.eda.choreography.domain.join.JoinStateMachine;
import com.eda.choreography.domain.message.ChoreographyMessage;
import com.eda.choreography.domain.plan.Conditions;
import com.eda.choreography.domain.plan.PlannedJoinWaits;
import com.eda.choreography.domain.plan.PlannedRoutes;
import com.eda.choreography.domain.step.JoinRunner;
import com.eda.choreography.domain.step.StepRunner;
import com.eda.choreography.domain.trace.TraceEntry;
import com.eda.choreography.infra.bpmn.BpmnPlanner;
import com.eda.choreography.infra.flows.FlowStore;
import com.eda.choreography.infra.flows.Flows;
import com.eda.choreography.infra.flows.StoredPlans;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * A flow's condition is changed while an instance of it runs. The running instance finishes on
 * the version it started on; an instance started after the change follows the new condition.
 */
class FlowChangeIT extends AbstractFlowIT {

    private static final Duration WAIT = Duration.ofSeconds(30);
    private static final String HIGH_RISK = "#result['risk'] == 'HIGH'";

    @Autowired
    Conditions conditions;

    @Autowired
    FlowStore store;

    @Test
    void aConditionChangedWhileAnInstanceRunsOnlyReachesInstancesStartedAfterIt() throws Exception {
        var suffix = unique("");
        var name = "order" + suffix;
        var assess = "assess" + suffix;
        var review = "review" + suffix;
        var reserve = "reserve" + suffix;
        var pay = "pay" + suffix;
        var ship = "ship" + suffix;
        var confirm = "confirm" + suffix;
        var drawn = fixture("order");
        for (var service : List.of("assess", "review", "reserve", "pay", "ship", "confirm")) {
            drawn = drawn.replace("name=\"" + service + "\"", "name=\"" + service + suffix + "\"");
        }
        createTopicsFor(assess, review, reserve, pay, ship, confirm);

        var planner = new BpmnPlanner();
        var plans = new StoredPlans(store, planner);
        var flows = new Flows(store, plans, planner, serviceTable, publisher);
        var routes = new PlannedRoutes(plans, conditions);
        var inAssess = new CountDownLatch(1);
        var goOn = new CountDownLatch(1);
        startStep(assess, message -> {
            if (message.input().containsKey("hold")) {
                inAssess.countDown();
                await(goOn);
            }
            return Map.of("risk", "LOW");
        }, routes);
        startStep(review, message -> Map.of("reviewer", "ana"), routes);
        startStep(reserve, message -> Map.of("quantity", 1), routes);
        startStep(pay, message -> Map.of("amount", 30), routes);
        startStep(ship, message -> Map.of("slot", "monday"), routes);
        start(containers.create(new JoinRunner(
                new StepRunner(confirm, message -> Map.of("confirmed", true), routes, publisher, compensations, serviceTable::isLive),
                new PlannedJoinWaits(plans, Duration.ofMinutes(5)),
                new JoinStateMachine(joinStore), deadlines, compensations, Clock.systemUTC())));
        startCompensator(confirm);

        try (var outcomes = outcomes()) {
            var before = flows.define(name, drawn);
            var running = flows.start(name, Map.of("hold", true));
            assertThat(inAssess.await(WAIT.toSeconds(), TimeUnit.SECONDS)).isTrue();

            // Every order is now reviewed, the low-risk ones too.
            var after = flows.define(name, drawn.replace(HIGH_RISK, "true"));
            goOn.countDown();
            var later = flows.start(name, Map.of());

            var done = collect(outcomes, completedTopic, List.of(running, later), 2, WAIT).stream()
                    .collect(Collectors.toMap(ChoreographyMessage::correlationId, Function.identity()));

            assertThat(after.version()).isNotEqualTo(before.version());
            assertThat(done.get(running).flowVersion()).isEqualTo(before.version());
            assertThat(steps(done.get(running))).doesNotContain(review);
            assertThat(done.get(later).flowVersion()).isEqualTo(after.version());
            assertThat(steps(done.get(later))).contains(review);
            assertThat(undone).isEmpty();
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(WAIT.toSeconds(), TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static List<String> steps(ChoreographyMessage message) {
        return message.trace().stream().map(TraceEntry::stepId).toList();
    }

    private static String fixture(String name) throws IOException {
        try (var in = FlowChangeIT.class.getResourceAsStream("/bpmn/" + name + ".bpmn")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
