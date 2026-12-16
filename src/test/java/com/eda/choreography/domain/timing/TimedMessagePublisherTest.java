package com.eda.choreography.domain.timing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eda.choreography.domain.message.ChoreographyMessage;
import com.eda.choreography.domain.step.MessagePublisher;
import com.eda.choreography.domain.timing.Timing.Kind;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TimedMessagePublisherTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), ZoneOffset.UTC);
    private final List<Timing> recorded = new ArrayList<>();
    private final List<ChoreographyMessage> sent = new ArrayList<>();

    private final MessagePublisher sending = new MessagePublisher() {
        @Override
        public void publish(String stepId, ChoreographyMessage message) {
            sent.add(message);
        }

        @Override
        public void publishCompleted(ChoreographyMessage message) {
            sent.add(message);
        }
    };

    @Test
    void recordsTheHandOnUnderTheStepHandedOnTo() {
        var publisher = new TimedMessagePublisher("inventory", sending, recorded::add, CLOCK);
        var message = ChoreographyMessage.start("order-1", "checkout", Map.of()).addressedTo("charge");

        publisher.publish("payment", message);

        assertThat(sent).containsExactly(message);
        assertThat(recorded).singleElement().isEqualTo(
                new Timing("order-1", "checkout", "charge", "inventory", Kind.SENT, CLOCK.instant()));
    }

    @Test
    void recordsACompletedRunUnderItsLastStep() {
        var publisher = new TimedMessagePublisher("shipping", sending, recorded::add, CLOCK);
        var done = ChoreographyMessage.start("order-1", "checkout", Map.of()).recordStep("ship", Map.of());

        publisher.publishCompleted(done);

        assertThat(recorded).singleElement().isEqualTo(
                new Timing("order-1", "checkout", "ship", "shipping", Kind.COMPLETED, CLOCK.instant()));
    }

    @Test
    void recordsNothingForAFailedSend() {
        MessagePublisher failing = new MessagePublisher() {
            @Override
            public void publish(String stepId, ChoreographyMessage message) {
                throw new IllegalStateException("broker down");
            }

            @Override
            public void publishCompleted(ChoreographyMessage message) {
                throw new IllegalStateException("broker down");
            }
        };
        var publisher = new TimedMessagePublisher("inventory", failing, recorded::add, CLOCK);

        assertThatThrownBy(() -> publisher.publish("payment", ChoreographyMessage.start("order-1", "checkout", Map.of())))
                .hasMessage("broker down");
        assertThat(recorded).isEmpty();
    }
}
