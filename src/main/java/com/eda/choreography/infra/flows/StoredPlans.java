package com.eda.choreography.infra.flows;

import com.eda.choreography.domain.plan.PlanModel;
import com.eda.choreography.domain.plan.Plans;
import com.eda.choreography.infra.bpmn.BpmnFlow;
import com.eda.choreography.infra.bpmn.BpmnPlanner;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The plans of the stored flows. A flow is read from the store on every lookup, so an upload
 * reaches every process at once, but each version is translated only once. An instance asks for
 * the version it started on, so a flow changed while it runs does not change under it.
 */
public class StoredPlans implements Plans {

    private final FlowStore store;
    private final BpmnPlanner planner;
    private final Map<String, Translated> translated = new ConcurrentHashMap<>();
    private final Map<String, PlanModel> versions = new ConcurrentHashMap<>();

    public StoredPlans(FlowStore store, BpmnPlanner planner) {
        this.store = Objects.requireNonNull(store, "store");
        this.planner = Objects.requireNonNull(planner, "planner");
    }

    @Override
    public Optional<PlanModel> forFlow(String flowName) {
        return store.find(flowName).map(bpmn -> translated.compute(flowName, (name, known) ->
                known != null && known.bpmn().equals(bpmn)
                        ? known
                        : new Translated(bpmn, planner.plan(new BpmnFlow(name, bpmn)))).plan());
    }

    @Override
    public Optional<PlanModel> forFlow(String flowName, String version) {
        if (version == null) {
            return forFlow(flowName);
        }
        var key = flowName + '@' + version;
        var known = versions.get(key);
        if (known != null) {
            return Optional.of(known);
        }
        return store.find(flowName, version).map(bpmn ->
                versions.computeIfAbsent(key, ignored -> planner.plan(new BpmnFlow(flowName, bpmn))));
    }

    private record Translated(String bpmn, PlanModel plan) {}
}
