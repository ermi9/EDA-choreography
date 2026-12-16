package com.eda.choreography.domain.timing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

import com.eda.choreography.domain.compensation.CompensationPublisher;
import com.eda.choreography.domain.compensation.CompensationRequest;
import com.eda.choreography.domain.message.ChoreographyMessage;
import com.eda.choreography.domain.timing.Timing.Kind;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TimedCompensationTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), ZoneOffset.UTC);
    private final List<Timing> recorded = new ArrayList<>();
    private final ChoreographyMessage charged = ChoreographyMessage.start("order-1", "checkout", Map.of())
            .recordStep("reserve", "inventory", Map.of())
            .recordStep("charge", "payment", Map.of());

    private final CompensationPublisher sending = new CompensationPublisher() {
        @Override
        public void publish(String stepId, CompensationRequest request) {
        }

        @Override
        public void publishCompensated(ChoreographyMessage instance) {
        }

        @Override
        public void publishFailed(CompensationRequest request) {
        }
    };

    @Test
    void recordsTheUndoCallAndAnswerUnderTheUndoneStep() {
        var undo = new TimedCompensationAction("payment", (entry, instance) -> {}, recorded::add, CLOCK);

        undo.undo(charged.trace().get(1), charged);

        assertThat(recorded).extracting(Timing::step, Timing::kind).containsExactly(
                tuple("charge", Kind.UNDO_CALLED),
                tuple("charge", Kind.UNDO_ANSWERED));
    }

    @Test
    void recordsAThrowingUndoAndPassesTheExceptionOn() {
        var undo = new TimedCompensationAction("payment", (entry, instance) -> {
            throw new IllegalStateException("down");
        }, recorded::add, CLOCK);

        assertThatThrownBy(() -> undo.undo(charged.trace().get(1), charged)).hasMessage("down");
        assertThat(recorded).extracting(Timing::kind).containsExactly(Kind.UNDO_CALLED, Kind.UNDO_THREW);
    }

    @Test
    void recordsUndoRequestsTheEndOfUndoingAndAParkedUndo() {
        var publisher = new TimedCompensationPublisher("payment", sending, recorded::add, CLOCK);
        var request = new CompensationRequest(
                "run-1", charged.trace().get(0).id(), charged.trace().get(1).id(), charged, Set.of());

        publisher.publish("inventory", request);
        publisher.publishCompensated(charged);
        publisher.publishFailed(request);

        assertThat(recorded).extracting(Timing::step, Timing::kind).containsExactly(
                tuple("reserve", Kind.UNDO_SENT),
                tuple("charge", Kind.COMPENSATED),
                tuple("reserve", Kind.UNDO_PARKED));
        assertThat(recorded).extracting(Timing::service).containsOnly("payment");
    }
}
