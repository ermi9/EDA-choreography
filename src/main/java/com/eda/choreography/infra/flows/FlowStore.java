package com.eda.choreography.infra.flows;

import java.util.Optional;
import java.util.SortedSet;

/**
 * Drawn flows, as BPMN XML, kept by name. Saving a flow again replaces it for new instances, but
 * every version saved is kept, so instances already running finish on the version they began on.
 */
public interface FlowStore {

    /** Stores a flow, replacing one of the same name, and keeps it under its {@link FlowVersion}. */
    void save(String name, String bpmn);

    /** The flow as it is stored now. */
    Optional<String> find(String name);

    /** The flow as it was saved at the given version. */
    Optional<String> find(String name, String version);

    SortedSet<String> names();
}
