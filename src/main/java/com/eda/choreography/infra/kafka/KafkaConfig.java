package com.eda.choreography.infra.kafka;

import com.eda.choreography.domain.compensation.CompensationPublisher;
import com.eda.choreography.domain.compensation.CompensationRequest;
import com.eda.choreography.domain.compensation.CompensationTrigger;
import com.eda.choreography.domain.join.JoinTimeoutNotices;
import com.eda.choreography.domain.message.ChoreographyMessage;
import com.eda.choreography.domain.resolution.ResolutionSource;
import com.eda.choreography.domain.step.MessagePublisher;
import com.eda.choreography.domain.timing.Timing;
import com.eda.choreography.domain.timing.Timings;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

/**
 * Kafka clients for choreography messages. Spring Boot 4 only auto-configures Kafka through
 * {@code spring-boot-kafka}, which this project does not use, so the clients are declared here.
 * Nothing connects until a message is sent or a step container starts.
 */
@Configuration(proxyBeanMethods = false)
public class KafkaConfig {

    @Bean
    ProducerFactory<String, ChoreographyMessage> choreographyProducerFactory(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers) {
        return new DefaultKafkaProducerFactory<>(
                Map.of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers),
                new StringSerializer(),
                MessageWireFormat.serializer());
    }

    @Bean
    KafkaTemplate<String, ChoreographyMessage> choreographyKafkaTemplate(
            ProducerFactory<String, ChoreographyMessage> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }

    @Bean
    ProducerFactory<String, CompensationRequest> compensationProducerFactory(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers) {
        return new DefaultKafkaProducerFactory<>(
                Map.of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers),
                new StringSerializer(),
                MessageWireFormat.serializer());
    }

    @Bean
    KafkaTemplate<String, CompensationRequest> compensationKafkaTemplate(
            ProducerFactory<String, CompensationRequest> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }

    @Bean
    CompensationPublisher compensationPublisher(
            KafkaTemplate<String, CompensationRequest> requests,
            KafkaTemplate<String, ChoreographyMessage> messages,
            @Value("${choreography.kafka.compensated-topic}") String compensatedTopic,
            @Value("${choreography.kafka.compensation-failed-topic}") String failedTopic,
            ResolutionSource resolutions) {
        return new KafkaCompensationPublisher(requests, messages, compensatedTopic, failedTopic, resolutions);
    }

    @Bean
    CompensationTrigger compensationTrigger(CompensationPublisher publisher) {
        return new CompensationTrigger(publisher);
    }

    @Bean
    MessagePublisher messagePublisher(
            KafkaTemplate<String, ChoreographyMessage> template,
            @Value("${choreography.kafka.completed-topic}") String completedTopic,
            ResolutionSource resolutions) {
        return new KafkaMessagePublisher(template, completedTopic, resolutions);
    }

    /**
     * Timing events, when {@code choreography.timing.enabled} is set; otherwise none are made.
     * Their producer never waits long for the broker, so a step is not held up by its timing.
     */
    @Bean
    Timings timings(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers,
            @Value("${choreography.timing.enabled}") boolean enabled,
            @Value("${choreography.timing.topic}") String topic) {
        if (!enabled) {
            return Timings.NONE;
        }
        var producers = new DefaultKafkaProducerFactory<String, Timing>(
                Map.of(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                        ProducerConfig.ACKS_CONFIG, "1",
                        ProducerConfig.MAX_BLOCK_MS_CONFIG, 100),
                new StringSerializer(),
                MessageWireFormat.serializer());
        return new KafkaTimings(new KafkaTemplate<>(producers), topic);
    }

    @Bean
    JoinTimeoutNotices joinTimeoutNotices(
            KafkaTemplate<String, ChoreographyMessage> template, ResolutionSource resolutions) {
        return new KafkaJoinTimeoutNotices(template, resolutions);
    }

    @Bean
    ConsumerFactory<String, ChoreographyMessage> choreographyConsumerFactory(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers,
            @Value("${choreography.kafka.session-timeout}") Duration sessionTimeout) {
        return new DefaultKafkaConsumerFactory<>(
                consumerProperties(bootstrapServers, sessionTimeout),
                new StringDeserializer(),
                MessageWireFormat.deserializer());
    }

    @Bean
    ConsumerFactory<String, CompensationRequest> compensationConsumerFactory(
            @Value("${spring.kafka.bootstrap-servers}") String bootstrapServers,
            @Value("${choreography.kafka.session-timeout}") Duration sessionTimeout) {
        return new DefaultKafkaConsumerFactory<>(
                consumerProperties(bootstrapServers, sessionTimeout),
                new StringDeserializer(),
                MessageWireFormat.deserializer(CompensationRequest.class));
    }

    @Bean
    StepContainerFactory stepContainerFactory(
            ConsumerFactory<String, ChoreographyMessage> messages,
            ConsumerFactory<String, CompensationRequest> requests,
            @Value("${choreography.compensation.retry-for}") Duration compensationRetryFor,
            @Value("${choreography.late-binding.wait}") Duration lateBindingWait,
            @Value("${choreography.host.concurrency}") int concurrency,
            Timings timings) {
        return new StepContainerFactory(
                messages, requests, compensationRetryFor, lateBindingWait, timings, Clock.systemUTC(), concurrency);
    }

    /**
     * A step that joins late, or a new consumer group, starts from the earliest unconsumed
     * message: requests already waiting on a step's topic must not be skipped. Offsets are
     * committed by the listener containers, never automatically.
     *
     * <p>Few records are taken per poll, so that steps which each wait out a call to a slow service
     * still finish within the five minutes after which Kafka takes the partition away.
     *
     * <p>A driver that stops sending heartbeats (it crashed, or its machine did) loses its
     * partitions after the session timeout, and another copy takes them up. Kafka's default is
     * 45 s, during which that driver's steps wait; heartbeats go every third of the timeout.
     */
    private static Map<String, Object> consumerProperties(String bootstrapServers, Duration sessionTimeout) {
        return Map.of(
                ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, (int) sessionTimeout.toMillis(),
                ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, (int) sessionTimeout.toMillis() / 3,
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers,
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 10,
                ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
    }
}
