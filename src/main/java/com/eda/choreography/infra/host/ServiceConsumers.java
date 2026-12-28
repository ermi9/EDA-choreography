package com.eda.choreography.infra.host;

import com.eda.choreography.domain.compensation.CompensationAction;
import com.eda.choreography.domain.compensation.CompensationPublisher;
import com.eda.choreography.domain.compensation.CompensationRunner;
import com.eda.choreography.domain.compensation.CompensationTrigger;
import com.eda.choreography.domain.join.ForkSkips;
import com.eda.choreography.domain.join.JoinDeadlines;
import com.eda.choreography.domain.join.JoinStateMachine;
import com.eda.choreography.domain.plan.Conditions;
import com.eda.choreography.domain.plan.PlannedJoinWaits;
import com.eda.choreography.domain.plan.PlannedRoutes;
import com.eda.choreography.domain.plan.Plans;
import com.eda.choreography.domain.resolution.ResolutionSource;
import com.eda.choreography.domain.step.JoinRunner;
import com.eda.choreography.domain.step.MessagePublisher;
import com.eda.choreography.domain.step.ServiceRunner;
import com.eda.choreography.domain.step.StepAction;
import com.eda.choreography.domain.step.StepRunner;
import com.eda.choreography.domain.timing.TimedCompensationAction;
import com.eda.choreography.domain.timing.TimedCompensationPublisher;
import com.eda.choreography.domain.timing.TimedMessagePublisher;
import com.eda.choreography.domain.timing.TimedStepAction;
import com.eda.choreography.domain.timing.Timings;
import com.eda.choreography.infra.kafka.StepContainerFactory;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.stream.Stream;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewPartitions;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.errors.TopicExistsException;
import org.springframework.kafka.listener.MessageListenerContainer;

/**
 * Starts what one service needs to take part in choreographies, whatever does its work: its step
 * and join on its input topic and its compensator on its compensation topic, routed by the stored
 * plans. The topics are created first, since discovery only names them.
 */
public class ServiceConsumers {

    private final Dependencies dependencies;
    private final PlannedRoutes routes;
    private final PlannedJoinWaits waits;

    /** What the consumers are built from. */
    public record Dependencies(
            String bootstrapServers,
            int partitions,
            StepContainerFactory containers,
            Plans plans,
            Conditions conditions,
            Duration defaultJoinTimeout,
            int defaultMaxRuns,
            MessagePublisher publisher,
            CompensationPublisher compensationPublisher,
            CompensationTrigger compensations,
            JoinStateMachine joins,
            JoinDeadlines deadlines,
            ForkSkips forks,
            ResolutionSource catalog,
            Timings timings) {}

    public ServiceConsumers(Dependencies dependencies) {
        this.dependencies = dependencies;
        this.routes = new PlannedRoutes(dependencies.plans(), dependencies.conditions(), dependencies.defaultMaxRuns());
        this.waits = new PlannedJoinWaits(dependencies.plans(), dependencies.defaultJoinTimeout());
    }

    /**
     * Starts the service's containers; the caller stops them. With timing on, the service's work,
     * its undos and its hand-ons are timed.
     */
    public List<MessageListenerContainer> start(String service, StepAction action, CompensationAction undo) {
        createTopics(service);
        var publisher = dependencies.publisher();
        var compensationPublisher = dependencies.compensationPublisher();
        var compensations = dependencies.compensations();
        var timings = dependencies.timings();
        if (timings != Timings.NONE) {
            var clock = Clock.systemUTC();
            action = new TimedStepAction(service, action, timings, clock);
            publisher = new TimedMessagePublisher(service, publisher, timings, clock);
            undo = new TimedCompensationAction(service, undo, timings, clock);
            compensationPublisher = new TimedCompensationPublisher(service, compensationPublisher, timings, clock);
            compensations = new CompensationTrigger(compensationPublisher);
        }
        var step = new StepRunner(service, action, routes, publisher, compensations,
                dependencies.catalog()::isLive, dependencies.forks());
        var join = new JoinRunner(step, waits, dependencies.joins(), dependencies.deadlines(),
                compensations, Clock.systemUTC());
        var compensator = new CompensationRunner(service, undo, dependencies.joins(), compensationPublisher);
        List<MessageListenerContainer> containers = List.of(
                dependencies.containers().create(new ServiceRunner(step, join, waits::isJoin)),
                dependencies.containers().create(compensator));
        containers.forEach(MessageListenerContainer::start);
        return containers;
    }

    /**
     * Creates the service's topics, or gives existing ones more partitions when they have fewer
     * than configured, so a raised concurrency takes effect. A partition is never taken away.
     * Adding partitions moves some runs' keys to a new partition, so a run that is midway at that
     * moment may see two of its messages handled out of turn: grow them while no runs are going.
     */
    private void createTopics(String service) {
        try (var admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, dependencies.bootstrapServers()))) {
            var topics = Stream.of(service + ".in", service + ".compensate")
                    .map(topic -> new NewTopic(topic, dependencies.partitions(), (short) 1))
                    .toList();
            // Only topics that were there before can have too few partitions. One just created has
            // enough, and the broker may not know it yet if asked right away.
            var existing = new ArrayList<String>();
            for (var created : admin.createTopics(topics).values().entrySet()) {
                try {
                    created.getValue().get();
                } catch (ExecutionException e) {
                    if (!(e.getCause() instanceof TopicExistsException)) {
                        throw e;
                    }
                    existing.add(created.getKey());
                }
            }
            var grow = new HashMap<String, NewPartitions>();
            admin.describeTopics(existing).allTopicNames().get().forEach((name, found) -> {
                if (found.partitions().size() < dependencies.partitions()) {
                    grow.put(name, NewPartitions.increaseTo(dependencies.partitions()));
                }
            });
            if (!grow.isEmpty()) {
                admin.createPartitions(grow).all().get();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while creating the topics of " + service, e);
        } catch (Exception e) {
            throw new IllegalStateException("could not create the topics of " + service, e);
        }
    }
}
