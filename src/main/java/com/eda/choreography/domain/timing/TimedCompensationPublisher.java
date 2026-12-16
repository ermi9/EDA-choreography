package com.eda.choreography.domain.timing;

import com.eda.choreography.domain.compensation.CompensationPublisher;
import com.eda.choreography.domain.compensation.CompensationRequest;
import com.eda.choreography.domain.message.ChoreographyMessage;
import com.eda.choreography.domain.timing.Timing.Kind;
import java.time.Clock;
import java.util.Objects;

/**
 * A compensation publisher that records, once the broker took them, each undo request handed
 * on, a run that is fully undone, and an undo parked for an operator.
 */
public final class TimedCompensationPublisher implements CompensationPublisher {

    private final String service;
    private final CompensationPublisher publisher;
    private final Timings timings;
    private final Clock clock;

    /** @param service the service whose steps and undos publish through this publisher */
    public TimedCompensationPublisher(String service, CompensationPublisher publisher, Timings timings, Clock clock) {
        this.service = Objects.requireNonNull(service, "service");
        this.publisher = Objects.requireNonNull(publisher, "publisher");
        this.timings = Objects.requireNonNull(timings, "timings");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public void publish(String stepId, CompensationRequest request) {
        publisher.publish(stepId, request);
        record(request.instance(), request.entry().stepId(), Kind.UNDO_SENT);
    }

    @Override
    public void publishCompensated(ChoreographyMessage instance) {
        publisher.publishCompensated(instance);
        record(instance, instance.trace().get(instance.trace().size() - 1).stepId(), Kind.COMPENSATED);
    }

    @Override
    public void publishFailed(CompensationRequest request) {
        publisher.publishFailed(request);
        record(request.instance(), request.entry().stepId(), Kind.UNDO_PARKED);
    }

    private void record(ChoreographyMessage instance, String step, Kind kind) {
        timings.record(new Timing(instance.correlationId(), instance.flowName(), step, service, kind, clock.instant()));
    }
}
