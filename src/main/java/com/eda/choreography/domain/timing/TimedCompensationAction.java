package com.eda.choreography.domain.timing;

import com.eda.choreography.domain.compensation.CompensationAction;
import com.eda.choreography.domain.message.ChoreographyMessage;
import com.eda.choreography.domain.timing.Timing.Kind;
import com.eda.choreography.domain.trace.TraceEntry;
import java.time.Clock;
import java.util.Objects;

/** A service's undo that records when it was called and when it answered or threw. */
public final class TimedCompensationAction implements CompensationAction {

    private final String service;
    private final CompensationAction action;
    private final Timings timings;
    private final Clock clock;

    public TimedCompensationAction(String service, CompensationAction action, Timings timings, Clock clock) {
        this.service = Objects.requireNonNull(service, "service");
        this.action = Objects.requireNonNull(action, "action");
        this.timings = Objects.requireNonNull(timings, "timings");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public void undo(TraceEntry entry, ChoreographyMessage instance) {
        record(instance, entry.stepId(), Kind.UNDO_CALLED);
        try {
            action.undo(entry, instance);
            record(instance, entry.stepId(), Kind.UNDO_ANSWERED);
        } catch (RuntimeException e) {
            record(instance, entry.stepId(), Kind.UNDO_THREW);
            throw e;
        }
    }

    private void record(ChoreographyMessage instance, String step, Kind kind) {
        timings.record(new Timing(instance.correlationId(), instance.flowName(), step, service, kind, clock.instant()));
    }
}
