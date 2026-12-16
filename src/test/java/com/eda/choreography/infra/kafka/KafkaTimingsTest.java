package com.eda.choreography.infra.kafka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.eda.choreography.domain.timing.Timing;
import com.eda.choreography.domain.timing.Timing.Kind;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.apache.kafka.clients.producer.MockProducer;
import org.apache.kafka.common.errors.TimeoutException;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.mock.MockProducerFactory;

class KafkaTimingsTest {

    private static final Timing CALLED =
            new Timing("order-1", "checkout", "charge", "payment", Kind.CALLED, Instant.parse("2026-12-16T10:00:00.123456Z"));

    @Test
    void sendsTheEventKeyedByRunAsPlainJson() {
        var producer = new MockProducer<>(true, null, new StringSerializer(), MessageWireFormat.<Timing>serializer());

        timingsOn(producer).record(CALLED);

        assertThat(producer.history()).singleElement().satisfies(record -> {
            assertThat(record.topic()).isEqualTo("choreography.timings");
            assertThat(record.key()).isEqualTo("order-1");
            var json = new String(MessageWireFormat.<Timing>serializer().serialize("t", record.value()), StandardCharsets.UTF_8);
            assertThat(json).contains("\"kind\":\"CALLED\"", "\"at\":\"2026-12-16T10:00:00.123456Z\"");
        });
    }

    @Test
    void returnsBeforeTheBrokerAnswersAndDropsAFailedSend() {
        var producer = new MockProducer<>(false, null, new StringSerializer(), MessageWireFormat.<Timing>serializer());

        assertThatCode(() -> timingsOn(producer).record(CALLED)).doesNotThrowAnyException();
        assertThat(producer.errorNext(new TimeoutException("broker unreachable"))).isTrue();
    }

    private static KafkaTimings timingsOn(MockProducer<String, Timing> producer) {
        return new KafkaTimings(new KafkaTemplate<>(new MockProducerFactory<>(() -> producer)), "choreography.timings");
    }
}
