package com.eda.choreography.domain.plan;

import com.eda.choreography.domain.message.ChoreographyMessage;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Finds the plan of a flow by its name, the name every message of that flow carries. */
@FunctionalInterface
public interface Plans {

    Optional<PlanModel> forFlow(String flowName);

    /**
     * The plan of the given version of a flow; a {@code null} version means the one stored now.
     * Plans that keep no versions have only the current one.
     */
    default Optional<PlanModel> forFlow(String flowName, String version) {
        return forFlow(flowName);
    }

    /** The plan the instance a message belongs to runs: its flow, at the version it started on. */
    default Optional<PlanModel> of(ChoreographyMessage message) {
        return forFlow(message.flowName(), message.flowVersion());
    }

    /** A fixed set of plans. */
    static Plans of(PlanModel... plans) {
        Map<String, PlanModel> byName = Arrays.stream(plans)
                .collect(Collectors.toUnmodifiableMap(PlanModel::flowName, Function.identity()));
        return flowName -> Optional.ofNullable(byName.get(flowName));
    }
}
