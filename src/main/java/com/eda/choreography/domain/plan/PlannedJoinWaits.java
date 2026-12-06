package com.eda.choreography.domain.plan;

import com.eda.choreography.domain.message.ChoreographyMessage;
import com.eda.choreography.domain.step.JoinWait;
import com.eda.choreography.domain.step.JoinWaits;
import java.time.Duration;
import java.util.Objects;

/**
 * How a join waits, read from the plan of the branch's flow: one branch per edge leaving the
 * fork, for the flow's join timeout, or for a default when the flow sets none.
 */
public final class PlannedJoinWaits implements JoinWaits {

    private final Plans plans;
    private final Duration defaultTimeout;

    public PlannedJoinWaits(Plans plans, Duration defaultTimeout) {
        this.plans = Objects.requireNonNull(plans, "plans");
        this.defaultTimeout = Objects.requireNonNull(defaultTimeout, "defaultTimeout");
    }

    /** Whether a step is a join in the flow a message's instance runs; a flow without a plan has none. */
    public boolean isJoin(ChoreographyMessage message, String step) {
        return plans.of(message)
                .flatMap(plan -> plan.node(step))
                .map(node -> node.kind() == PlanNode.Kind.JOIN)
                .orElse(false);
    }

    @Override
    public JoinWait forJoin(ChoreographyMessage branch, String joinStep) {
        var plan = plans.of(branch).orElseThrow(() ->
                new NoRouteException("there is no plan for flow " + branch.flowName()));
        return new JoinWait(plan.expectedBranches(joinStep), plan.joinTimeout().orElse(defaultTimeout));
    }
}
