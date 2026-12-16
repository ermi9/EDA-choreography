package com.eda.choreography.domain.timing;

import com.eda.choreography.domain.message.ChoreographyMessage;
import com.eda.choreography.domain.step.MessagePublisher;
import com.eda.choreography.domain.timing.Timing.Kind;
import java.time.Clock;
import java.util.Objects;

/**
 * A publisher that records when each message was handed on, once the broker took it, and when a
 * run completed. Nothing is recorded for a send that failed.
 */
public final class TimedMessagePublisher implements MessagePublisher {

    private final String service;
    private final MessagePublisher publisher;
    private final Timings timings;
    private final Clock clock;

    /** @param service the service whose steps publish through this publisher */
    public TimedMessagePublisher(String service, MessagePublisher publisher, Timings timings, Clock clock) {
        this.service = Objects.requireNonNull(service, "service");
        this.publisher = Objects.requireNonNull(publisher, "publisher");
        this.timings = Objects.requireNonNull(timings, "timings");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public void publish(String stepId, ChoreographyMessage message) {
        publisher.publish(stepId, message);
        var step = message.step() != null ? message.step() : stepId;
        record(message, step, Kind.SENT);
    }

    @Override
    public void publishCompleted(ChoreographyMessage message) {
        publisher.publishCompleted(message);
        var last = message.trace().get(message.trace().size() - 1).stepId();
        record(message, last, Kind.COMPLETED);
    }

    private void record(ChoreographyMessage message, String step, Kind kind) {
        timings.record(new Timing(message.correlationId(), message.flowName(), step, service, kind, clock.instant()));
    }
}
