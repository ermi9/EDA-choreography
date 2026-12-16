package com.eda.choreography.domain.timing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.eda.choreography.domain.message.ChoreographyMessage;
import com.eda.choreography.domain.timing.Timing.Kind;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TimedStepActionTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-16T10:00:00Z"), ZoneOffset.UTC);
    private final List<Timing> recorded = new ArrayList<>();

    @Test
    void recordsTheCallAndTheAnswerOfTheStepTheMessageNames() {
        var action = new TimedStepAction("payment", message -> Map.of("paid", true), recorded::add, CLOCK);
        var message = ChoreographyMessage.start("order-1", "checkout", Map.of()).addressedTo("charge");

        assertThat(action.execute(message)).isEqualTo(Map.of("paid", true));

        assertThat(recorded).extracting(Timing::kind).containsExactly(Kind.CALLED, Kind.ANSWERED);
        assertThat(recorded).allSatisfy(timing -> {
            assertThat(timing.run()).isEqualTo("order-1");
            assertThat(timing.flow()).isEqualTo("checkout");
            assertThat(timing.step()).isEqualTo("charge");
            assertThat(timing.service()).isEqualTo("payment");
            assertThat(timing.at()).isEqualTo(CLOCK.instant());
        });
    }

    @Test
    void aMessageNamingNoStepIsForTheStepNamedAfterTheService() {
        var action = new TimedStepAction("payment", message -> Map.of(), recorded::add, CLOCK);

        action.execute(ChoreographyMessage.start("order-1", "checkout", Map.of()));

        assertThat(recorded).extracting(Timing::step).containsOnly("payment");
    }

    @Test
    void recordsAThrowAndPassesTheExceptionOn() {
        var action = new TimedStepAction("payment", message -> {
            throw new IllegalStateException("down");
        }, recorded::add, CLOCK);

        assertThatThrownBy(() -> action.execute(ChoreographyMessage.start("order-1", "checkout", Map.of())))
                .hasMessage("down");
        assertThat(recorded).extracting(Timing::kind).containsExactly(Kind.CALLED, Kind.THREW);
    }
}
