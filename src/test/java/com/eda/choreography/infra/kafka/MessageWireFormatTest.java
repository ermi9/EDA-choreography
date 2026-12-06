package com.eda.choreography.infra.kafka;

import static org.assertj.core.api.Assertions.assertThat;

import com.eda.choreography.domain.compensation.CompensationRequest;
import com.eda.choreography.domain.message.ChoreographyMessage;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.serializer.SerializationUtils;
import tools.jackson.databind.json.JsonMapper;

class MessageWireFormatTest {

    private static final String TOPIC = "B.in";

    private final ChoreographyMessage message = ChoreographyMessage.start("order-42", "checkout", Map.of("sku", "X-1", "quantity", 10))
            .recordStep("A", Map.of("quantity", 10))
            .recordStep("B", Map.of("amount", 30, "lines", List.of(Map.of("sku", "X-1", "express", true))));

    @Test
    void aMessageSurvivesTheWireUnchanged() {
        var headers = new RecordHeaders();
        var bytes = MessageWireFormat.serializer().serialize(TOPIC, headers, message);

        assertThat(MessageWireFormat.deserializer().deserialize(TOPIC, headers, bytes)).isEqualTo(message);
    }

    @Test
    void theFlowVersionSurvivesTheWire() {
        var pinned = ChoreographyMessage.start("order-42", "checkout", "3f2a9c1b0d4e", Map.of()).recordStep("A", Map.of());
        var bytes = MessageWireFormat.serializer().serialize(TOPIC, new RecordHeaders(), pinned);

        assertThat(MessageWireFormat.deserializer().deserialize(TOPIC, new RecordHeaders(), bytes)).isEqualTo(pinned);
    }

    @Test
    void aFailedStepSurvivesTheWire() {
        var failed = message.recordFailure("C");
        var bytes = MessageWireFormat.serializer().serialize(TOPIC, new RecordHeaders(), failed);

        assertThat(MessageWireFormat.deserializer().deserialize(TOPIC, new RecordHeaders(), bytes)).isEqualTo(failed);
    }

    @Test
    void aCompensationRequestSurvivesTheWireWithItsSchemaFieldNames() {
        var failed = message.recordFailure("C");
        var request = new CompensationRequest(
                "run-1", failed.trace().get(1).id(), "run-1", failed, Set.of(failed.trace().get(0).id()));

        var bytes = MessageWireFormat.serializer().serialize("B.compensate", new RecordHeaders(), request);

        assertThat(JsonMapper.builder().build().readTree(bytes).propertyNames())
                .containsExactlyInAnyOrder("runId", "entryId", "previousId", "instance", "alreadyUndone");
        assertThat(MessageWireFormat.deserializer(CompensationRequest.class)
                .deserialize("B.compensate", new RecordHeaders(), bytes)).isEqualTo(request);
    }

    @Test
    void aCompensationRequestWithoutAlreadyUndoneLeavesNothingOut() {
        // Requests written before the field existed, or by a service that never sends it.
        var failed = message.recordFailure("C");
        var request = new CompensationRequest("run-1", failed.trace().get(1).id(), "run-1", failed);
        var json = JsonMapper.builder().build();
        var tree = (tools.jackson.databind.node.ObjectNode) json.readTree(
                MessageWireFormat.serializer().serialize("B.compensate", new RecordHeaders(), request));
        tree.remove("alreadyUndone");

        var read = MessageWireFormat.deserializer(CompensationRequest.class)
                .deserialize("B.compensate", new RecordHeaders(), json.writeValueAsBytes(tree));

        assertThat(read).isEqualTo(request);
        assertThat(read.alreadyUndone()).isEmpty();
    }

    @Test
    void writesNoJavaTypeHeaders() {
        // The schema is the contract, not a class name: consumers in other codebases must not need ours.
        var headers = new RecordHeaders();
        MessageWireFormat.serializer().serialize(TOPIC, headers, message);

        assertThat(headers.toArray()).isEmpty();
    }

    @Test
    void writesTheSchemaFieldNames() {
        var bytes = MessageWireFormat.serializer().serialize(TOPIC, new RecordHeaders(), message);
        var json = JsonMapper.builder().build().readTree(bytes);

        assertThat(json.propertyNames()).containsExactlyInAnyOrder("correlationId", "flowName", "flowVersion", "input", "trace", "results", "step");
        assertThat(json.get("trace").get(0).propertyNames()).containsExactlyInAnyOrder(
                "id", "parents", "correlationId", "stepId", "service", "outcome", "resultRef");
        assertThat(json.get("trace").get(1).get("parents").get(0).asString())
                .isEqualTo(json.get("trace").get(0).get("id").asString());
        var reserveResult = json.get("results").get(json.get("trace").get(0).get("resultRef").asString());
        assertThat(reserveResult.isObject()).isTrue();
        assertThat(reserveResult.get("quantity").asInt()).isEqualTo(10);
    }

    @Test
    void aMessageAddressedToAStepOfAServiceThatRunsSeveralSurvivesTheWire() {
        var addressed = message.recordStep("notify-buyer", "notify", Map.of("sent", true)).addressedTo("notify-seller");
        var bytes = MessageWireFormat.serializer().serialize(TOPIC, new RecordHeaders(), addressed);

        assertThat(MessageWireFormat.deserializer().deserialize(TOPIC, new RecordHeaders(), bytes)).isEqualTo(addressed);
    }

    @Test
    void aMessageWrittenBeforeStepsNamedTheirServiceReadsAsStepsNamedAfterIt() {
        var json = """
                {"correlationId":"order-42","flowName":"checkout","input":{},
                 "trace":[{"id":"A:1","parents":[],"correlationId":"order-42","stepId":"A",
                           "outcome":"COMPLETED","resultRef":"A:1"}],
                 "results":{"A:1":{"quantity":10}}}
                """;

        var read = MessageWireFormat.deserializer()
                .deserialize(TOPIC, new RecordHeaders(), json.getBytes(StandardCharsets.UTF_8));

        assertThat(read.step()).isNull();
        assertThat(read.trace()).singleElement().satisfies(entry -> assertThat(entry.service()).isEqualTo("A"));
    }

    @Test
    void ignoresFieldsAddedByALaterSchemaVersion() {
        var json = """
                {"correlationId":"order-42","flowName":"checkout","input":{},"trace":[],"results":{},"addedLater":{"x":1}}
                """;

        var read = MessageWireFormat.deserializer()
                .deserialize(TOPIC, new RecordHeaders(), json.getBytes(StandardCharsets.UTF_8));

        assertThat(read).isEqualTo(ChoreographyMessage.start("order-42", "checkout", Map.of()));
    }

    @Test
    void aMessageThatCannotBeReadIsFlaggedInsteadOfThrown() {
        // A poison record must not wedge the consumer in a redelivery loop.
        var headers = new RecordHeaders();
        var notJson = "not json".getBytes(StandardCharsets.UTF_8);

        assertThat(MessageWireFormat.deserializer().deserialize(TOPIC, headers, notJson)).isNull();
        assertThat(headers.lastHeader(SerializationUtils.VALUE_DESERIALIZER_EXCEPTION_HEADER)).isNotNull();
    }

    @Test
    void aMessageThatBreaksTheDomainRulesIsFlaggedToo() {
        var headers = new RecordHeaders();
        var orphanResult = """
                {"correlationId":"order-42","flowName":"checkout","input":{},"trace":[],"results":{"ghost":{"quantity":10}}}
                """.getBytes(StandardCharsets.UTF_8);

        assertThat(MessageWireFormat.deserializer().deserialize(TOPIC, headers, orphanResult)).isNull();
        assertThat(headers.lastHeader(SerializationUtils.VALUE_DESERIALIZER_EXCEPTION_HEADER)).isNotNull();
    }
}
