package com.eda.choreography.domain.timing;

import com.eda.choreography.domain.message.ChoreographyMessage;
import com.eda.choreography.domain.step.StepAction;
import com.eda.choreography.domain.timing.Timing.Kind;
import java.time.Clock;
import java.util.Map;
import java.util.Objects;

/** A service's work that records when it was called and when it answered or threw. */
public final class TimedStepAction implements StepAction {

    private final String service;
    private final StepAction action;
    private final Timings timings;
    private final Clock clock;

    public TimedStepAction(String service, StepAction action, Timings timings, Clock clock) {
        this.service = Objects.requireNonNull(service, "service");
        this.action = Objects.requireNonNull(action, "action");
        this.timings = Objects.requireNonNull(timings, "timings");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public Map<String, ?> execute(ChoreographyMessage message) {
        var step = message.step() != null ? message.step() : service;
        record(message, step, Kind.CALLED);
        try {
            var result = action.execute(message);
            record(message, step, Kind.ANSWERED);
            return result;
        } catch (RuntimeException e) {
            record(message, step, Kind.THREW);
            throw e;
        }
    }

    private void record(ChoreographyMessage message, String step, Kind kind) {
        timings.record(new Timing(message.correlationId(), message.flowName(), step, service, kind, clock.instant()));
    }
}
