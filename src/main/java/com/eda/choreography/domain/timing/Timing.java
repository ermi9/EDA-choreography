package com.eda.choreography.domain.timing;

import java.time.Instant;
import java.util.Objects;

/**
 * One moment in a run.
 *
 * @param run     the instance (its correlation id)
 * @param flow    the flow it runs
 * @param step    the step the moment belongs to; for {@link Kind#SENT}, the step handed on to, and for
 *                a run's end, its last step
 * @param service the service where it happened
 * @param kind    what happened
 * @param at      when, by the clock of the service's engine
 */
public record Timing(String run, String flow, String step, String service, Kind kind, Instant at) {

    /** What a moment marks. */
    public enum Kind {
        /** A message for the step was handed to the broker. */
        SENT,
        /** The step's engine took the message from the broker. */
        PICKED,
        /** The engine called the service's own work. */
        CALLED,
        /** The service's work returned. */
        ANSWERED,
        /** The service's work threw. */
        THREW,
        /** The engine gave up on the step after its retries; it counts as failed. */
        GAVE_UP,
        /** The run ran its last step. */
        COMPLETED,
        /** A request to undo the step was handed to the broker. */
        UNDO_SENT,
        /** The engine called the service's undo of the step. */
        UNDO_CALLED,
        /** The undo returned. */
        UNDO_ANSWERED,
        /** The undo threw. */
        UNDO_THREW,
        /** The undo was given up and parked for an operator. */
        UNDO_PARKED,
        /** Every completed step of the run has been undone. */
        COMPENSATED
    }

    public Timing {
        Objects.requireNonNull(run, "run");
        Objects.requireNonNull(flow, "flow");
        Objects.requireNonNull(step, "step");
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(at, "at");
    }
}
