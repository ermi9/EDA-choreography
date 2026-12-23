package com.eda.choreography.infra.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import com.eda.choreography.domain.compensation.CompensationRequest;
import com.eda.choreography.domain.compensation.CompensationTrigger;
import com.eda.choreography.domain.message.ChoreographyMessage;
import com.eda.choreography.domain.step.LinearFlow;
import com.eda.choreography.domain.step.MessagePublisher;
import com.eda.choreography.domain.step.StepRunner;
import com.eda.choreography.domain.timing.TimedMessagePublisher;
import com.eda.choreography.domain.timing.TimedStepAction;
import com.eda.choreography.domain.timing.Timing;
import com.eda.choreography.domain.timing.Timing.Kind;
import com.eda.choreography.infra.AbstractInfraIT;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.kafka.test.utils.ContainerTestUtils;

/**
 * With timing on, a run over a real broker leaves the moments that split its time into waiting
 * (handed on to picked up), service (called to answered) and engine (the rest), in order.
 */
class TimingFlowIT extends AbstractInfraIT {

    private static final LinearFlow FLOW = LinearFlow.of("timed", "first", "second");

    @Autowired
    MessagePublisher publisher;

    @Autowired
    CompensationTrigger compensations;

    @Autowired
    ConsumerFactory<String, ChoreographyMessage> messages;

    @Autowired
    ConsumerFactory<String, CompensationRequest> requests;

    @Value("${choreography.kafka.completed-topic}")
    String completedTopic;

    private final List<Timing> recorded = new CopyOnWriteArrayList<>();
    private final List<MessageListenerContainer> running = new ArrayList<>();

    @AfterEach
    void stopSteps() {
        running.forEach(MessageListenerContainer::stop);
    }

    @Test
    void aRunRecordsEachStepsMomentsInOrder() throws Exception {
        createTopics("first.in", "second.in", completedTopic);
        registerWithDiscovery("first", "second");
        var containers = new StepContainerFactory(
                messages, requests, Duration.ofSeconds(2), Duration.ofSeconds(3), recorded::add, Clock.systemUTC(), 1);
        for (var step : FLOW.steps()) {
            var action = new TimedStepAction(step, message -> Map.of("ok", true), recorded::add, Clock.systemUTC());
            var timedPublisher = new TimedMessagePublisher(step, publisher, recorded::add, Clock.systemUTC());
            var container = containers.create(new StepRunner(step, action, FLOW, timedPublisher, compensations));
            container.start();
            running.add(container);
            ContainerTestUtils.waitForAssignment(container, PARTITIONS);
        }
        var run = "run-" + UUID.randomUUID();

        publisher.publish(FLOW.first(), ChoreographyMessage.start(run, FLOW.flowName(), Map.of()));

        var deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (recorded.stream().noneMatch(timing -> timing.kind() == Kind.COMPLETED) && System.nanoTime() < deadline) {
            Thread.sleep(50);
        }
        assertThat(recorded).allSatisfy(timing -> assertThat(timing.run()).isEqualTo(run));
        // A hand-on is recorded once the broker has it, by which time the next step may already
        // have picked it up: SENT comes after the step that sent it, anywhere before the end.
        var sent = recorded.stream().filter(timing -> timing.kind() == Kind.SENT).toList();
        assertThat(sent).extracting(Timing::step).containsExactly("second");
        assertThat(recorded).extracting(Timing::step, Timing::kind)
                .filteredOn(moment -> moment.toList().get(1) != Kind.SENT)
                .containsExactly(
                        tuple("first", Kind.PICKED),
                        tuple("first", Kind.CALLED),
                        tuple("first", Kind.ANSWERED),
                        tuple("second", Kind.PICKED),
                        tuple("second", Kind.CALLED),
                        tuple("second", Kind.ANSWERED),
                        tuple("second", Kind.COMPLETED));
        var firstAnswered = recorded.stream().filter(timing -> timing.step().equals("first")
                && timing.kind() == Kind.ANSWERED).findFirst().orElseThrow();
        var completed = recorded.get(recorded.size() - 1);
        assertThat(sent.get(0).at()).isAfterOrEqualTo(firstAnswered.at()).isBeforeOrEqualTo(completed.at());
    }
}
