package com.eda.choreography.infra.bpmn;

import static org.assertj.core.api.Assertions.assertThat;

import com.eda.choreography.domain.plan.PlanEdge;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The chains in {@code benchmarks/speed/flows} translate into that many relay steps in a row. A
 * service with one step names it, so the one-step chain's step is {@code relay}.
 */
class BenchmarkFlowsTest {

    @ParameterizedTest
    @ValueSource(ints = {1, 5, 10})
    void aChainRunsItsRelayStepsOneAfterAnother(int length) throws IOException {
        var name = "chain-" + length;
        var plan = new BpmnPlanner().plan(
                new BpmnFlow(name, Files.readString(Path.of("benchmarks/speed/flows/" + name + ".bpmn"))));

        assertThat(plan.services()).containsExactly("relay");
        assertThat(plan.start()).isEqualTo(length == 1 ? "relay" : "Task_relay_1");
        for (int i = 1; i < length; i++) {
            assertThat(plan.outgoing("Task_relay_" + i)).extracting(PlanEdge::to).containsExactly("Task_relay_" + (i + 1));
        }
        assertThat(plan.outgoing(length == 1 ? "relay" : "Task_relay_" + length)).isEmpty();
    }
}
