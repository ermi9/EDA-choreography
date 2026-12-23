package com.eda.choreography.infra.kafka;

import com.eda.choreography.domain.compensation.CompensationRequest;
import com.eda.choreography.domain.compensation.CompensationRunner;
import com.eda.choreography.domain.message.ChoreographyMessage;
import com.eda.choreography.domain.step.JoinRunner;
import com.eda.choreography.domain.step.NextHopUnavailableException;
import com.eda.choreography.domain.step.ServiceRunner;
import com.eda.choreography.domain.step.StepRejectedException;
import com.eda.choreography.domain.step.StepRunner;
import com.eda.choreography.domain.step.UncertainOutcomeException;
import com.eda.choreography.domain.timing.Timing;
import com.eda.choreography.domain.timing.Timing.Kind;
import com.eda.choreography.domain.timing.Timings;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.function.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.listener.MessageListener;
import org.springframework.util.backoff.ExponentialBackOff;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Builds the Kafka listeners that feed one service: a step's or join's {@code <step>.in}, and
 * its {@code <step>.compensate}. The caller starts and stops the containers.
 *
 * <p>The consumer group is the step id (plus {@code -compensate} for compensation), so every
 * running copy of a service shares that step's work and each message is handled by one of them.
 *
 * <p>Offsets are committed per record, after the runner returns, which is after anything it
 * published was acknowledged by the broker: at-least-once, never a lost hop.
 *
 * <p>A step that throws is retried twice, a second apart, and then fails: the runner records
 * the failure and the instance is undone or the failure goes to the join. If even that cannot
 * be published, the record is delivered again. A step whose service refused the work
 * ({@link StepRejectedException}) fails without being retried. One whose work may have happened
 * ({@link UncertainOutcomeException}) is retried, and then recorded as uncertain, which has it undone.
 *
 * <p>A step whose next service takes no work yet ({@link NextHopUnavailableException}) is tried
 * again with a growing pause (half a second doubling up to five) for as long as the configured
 * late-binding wait, since a late-bound service may still register. Then the runner gives up on
 * that next step instead (see {@link StepRunner#failNextHop}). While it waits, the records
 * behind it on its partition wait too, which is why the wait is kept short.
 *
 * <p>A compensation that throws is retried for longer, with a growing pause (1 s doubling up to
 * 30 s), because most undo failures are passing outages. Once the configured time is spent the
 * request is parked for an operator (see {@link CompensationRunner#giveUp}) instead of blocking
 * the partition for every other instance. A record that cannot be read is logged and skipped at
 * once (see {@link MessageWireFormat}).
 *
 * <p>A service handles up to {@code concurrency} messages at once, one thread per partition of its
 * topic. Messages are keyed by run, and a run's messages share a partition, so one run's steps,
 * branches and timeout notices are still handled strictly in turn; only different runs overlap.
 * A message that is being retried holds up only the runs on its own partition.
 *
 * <p>With timing on, a step's listener records when it picked a message up (again on each retry)
 * and when it gave up on one.
 */
public class StepContainerFactory {

    private static final Logger LOG = LoggerFactory.getLogger(StepContainerFactory.class);

    private static final FixedBackOff RETRY_TWICE_A_SECOND_APART = new FixedBackOff(1_000L, 2L);
    private final ConsumerFactory<String, ChoreographyMessage> messages;
    private final ConsumerFactory<String, CompensationRequest> requests;
    private final Duration compensationRetryFor;
    private final Duration lateBindingWait;
    private final Timings timings;
    private final Clock clock;
    private final int concurrency;

    /**
     * @param compensationRetryFor how long a failing compensation is retried before it is parked
     * @param lateBindingWait      how long a step waits for its next service to take work
     */
    public StepContainerFactory(
            ConsumerFactory<String, ChoreographyMessage> messages,
            ConsumerFactory<String, CompensationRequest> requests,
            Duration compensationRetryFor,
            Duration lateBindingWait) {
        this(messages, requests, compensationRetryFor, lateBindingWait, Timings.NONE, Clock.systemUTC(), 1);
    }

    /**
     * @param timings     where a step's listener records picking up and giving up
     * @param concurrency how many messages a service handles at once; above its topic's partition
     *                    count, the extra threads stay idle
     */
    public StepContainerFactory(
            ConsumerFactory<String, ChoreographyMessage> messages,
            ConsumerFactory<String, CompensationRequest> requests,
            Duration compensationRetryFor,
            Duration lateBindingWait,
            Timings timings,
            Clock clock,
            int concurrency) {
        if (concurrency < 1) {
            throw new IllegalArgumentException("concurrency must be at least 1, was " + concurrency);
        }
        this.concurrency = concurrency;
        this.timings = Objects.requireNonNull(timings, "timings");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.requests = Objects.requireNonNull(requests, "requests");
        this.compensationRetryFor = Objects.requireNonNull(compensationRetryFor, "compensationRetryFor");
        this.lateBindingWait = Objects.requireNonNull(lateBindingWait, "lateBindingWait");
    }

    public ConcurrentMessageListenerContainer<String, ChoreographyMessage> create(StepRunner runner) {
        return messageContainer(
                runner.stepId(),
                record -> runner.handle(record.value()),
                record -> runner.fail(record.value()),
                record -> runner.failUncertain(record.value()),
                record -> runner.failNextHop(record.value()));
    }

    /**
     * A join's topic carries its branches and its timeout notices, both keyed by correlation id,
     * so one consumer takes an instance's branches and its timeout strictly in turn.
     */
    public ConcurrentMessageListenerContainer<String, ChoreographyMessage> create(JoinRunner runner) {
        return messageContainer(runner.stepId(), forJoin(runner, runner::handle), forJoin(runner, runner::fail),
                forJoin(runner, runner::failUncertain),
                forJoin(runner, runner::failNextHop));
    }

    /**
     * A service that runs plain steps and join steps, as each message's flow says. Its topic
     * carries both, and the timeout notices of its joins.
     */
    public ConcurrentMessageListenerContainer<String, ChoreographyMessage> create(ServiceRunner runner) {
        return messageContainer(runner.stepId(),
                orTimeOut(runner::timeOut, runner::handle),
                orTimeOut(runner::timeOut, runner::fail),
                orTimeOut(runner::timeOut, runner::failUncertain),
                orTimeOut(runner::timeOut, runner::failNextHop));
    }

    private static Consumer<ConsumerRecord<String, ChoreographyMessage>> forJoin(
            JoinRunner runner, Consumer<ChoreographyMessage> branch) {
        return orTimeOut(runner::timeOut, branch);
    }

    private static Consumer<ConsumerRecord<String, ChoreographyMessage>> orTimeOut(
            Consumer<String> timeOut, Consumer<ChoreographyMessage> branch) {
        return record -> {
            if (KafkaJoinTimeoutNotices.isTimeoutNotice(record.headers())) {
                timeOut.accept(record.key());
            } else {
                branch.accept(record.value());
            }
        };
    }

    public ConcurrentMessageListenerContainer<String, CompensationRequest> create(CompensationRunner runner) {
        var properties = new ContainerProperties(StepTopics.compensationTopic(runner.stepId()));
        properties.setGroupId(runner.stepId() + "-compensate");
        properties.setAckMode(ContainerProperties.AckMode.RECORD);
        properties.setMessageListener(
                (MessageListener<String, CompensationRequest>) record -> runner.handle(record.value()));

        var container = new ConcurrentMessageListenerContainer<>(requests, properties);
        container.setBeanName("compensate-" + runner.stepId());
        container.setConcurrency(concurrency);
        container.setCommonErrorHandler(new DefaultErrorHandler(
                (record, exception) -> {
                    var request = (CompensationRequest) record.value();
                    if (request == null) {
                        LOG.error("compensator {} skips an unreadable record of {} at {}-{}@{}", runner.stepId(),
                                record.key(), record.topic(), record.partition(), record.offset(), exception);
                        return;
                    }
                    LOG.error("compensator {} parks entry {} of {} after retrying for {}", runner.stepId(),
                            request.entryId(), record.key(), compensationRetryFor, exception);
                    runner.giveUp(request);
                },
                growingPauseFor(compensationRetryFor)));
        return container;
    }

    private static boolean causedBy(Throwable exception, Class<? extends Throwable> type) {
        for (var cause = exception; cause != null; cause = cause.getCause()) {
            if (type.isInstance(cause)) {
                return true;
            }
        }
        return false;
    }

    private static ExponentialBackOff growingPauseUpTo5sFor(Duration total) {
        var backOff = new ExponentialBackOff(500L, 2.0);
        backOff.setMaxInterval(5_000L);
        backOff.setMaxElapsedTime(total.toMillis());
        return backOff;
    }

    private static ExponentialBackOff growingPauseFor(Duration total) {
        var backOff = new ExponentialBackOff(1_000L, 2.0);
        backOff.setMaxInterval(30_000L);
        backOff.setMaxElapsedTime(total.toMillis());
        return backOff;
    }

    private ConcurrentMessageListenerContainer<String, ChoreographyMessage> messageContainer(
            String stepId,
            Consumer<ConsumerRecord<String, ChoreographyMessage>> handle,
            Consumer<ConsumerRecord<String, ChoreographyMessage>> giveUp,
            Consumer<ConsumerRecord<String, ChoreographyMessage>> giveUpUncertain,
            Consumer<ConsumerRecord<String, ChoreographyMessage>> giveUpOnNextHop) {
        var properties = new ContainerProperties(StepTopics.inputTopic(stepId));
        properties.setGroupId(stepId);
        properties.setAckMode(ContainerProperties.AckMode.RECORD);
        properties.setMessageListener((MessageListener<String, ChoreographyMessage>) record -> {
            time(stepId, record, Kind.PICKED);
            handle.accept(record);
        });

        var container = new ConcurrentMessageListenerContainer<>(messages, properties);
        container.setBeanName("step-" + stepId);
        container.setConcurrency(concurrency);
        var errorHandler = new DefaultErrorHandler(
                (record, exception) -> {
                    time(stepId, cast(record), Kind.GAVE_UP);
                    giveUpOn(stepId, cast(record), exception,
                            causedBy(exception, NextHopUnavailableException.class) ? giveUpOnNextHop
                                    : causedBy(exception, UncertainOutcomeException.class) ? giveUpUncertain : giveUp);
                },
                RETRY_TWICE_A_SECOND_APART);
        errorHandler.setBackOffFunction((record, exception) ->
                causedBy(exception, NextHopUnavailableException.class) ? growingPauseUpTo5sFor(lateBindingWait) : null);
        errorHandler.addNotRetryableExceptions(StepRejectedException.class);
        container.setCommonErrorHandler(errorHandler);
        return container;
    }

    /** Records a moment of a step's message; timeout notices and unreadable records have none. */
    private void time(String service, ConsumerRecord<String, ChoreographyMessage> record, Kind kind) {
        var message = record.value();
        if (timings == Timings.NONE || message == null) {
            return;
        }
        var step = message.step() != null ? message.step() : service;
        timings.record(new Timing(message.correlationId(), message.flowName(), step, service, kind, clock.instant()));
    }

    /**
     * Called once the retries are spent, or at once for a record that cannot be read. Such a
     * record has no message to fail with, so it is only logged. If giving up throws, the error
     * handler delivers the record again.
     */
    private static void giveUpOn(
            String stepId,
            ConsumerRecord<String, ChoreographyMessage> record,
            Exception exception,
            Consumer<ConsumerRecord<String, ChoreographyMessage>> giveUp) {
        if (record.value() == null && !KafkaJoinTimeoutNotices.isTimeoutNotice(record.headers())) {
            LOG.error("step {} skips an unreadable record of {} at {}-{}@{}", stepId, record.key(),
                    record.topic(), record.partition(), record.offset(), exception);
            return;
        }
        LOG.warn("step {} gives up on {} after retries", stepId, record.key(), exception);
        giveUp.accept(record);
    }

    @SuppressWarnings("unchecked")
    private static ConsumerRecord<String, ChoreographyMessage> cast(ConsumerRecord<?, ?> record) {
        return (ConsumerRecord<String, ChoreographyMessage>) record;
    }
}
