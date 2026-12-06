package com.eda.choreography.domain.step;

import com.eda.choreography.domain.message.ChoreographyMessage;
import java.time.Duration;

/**
 * How a join waits, by flow. One join service can close forks of several flows, each with its
 * own number of branches and its own timeout, so the join asks with each branch, which names
 * its flow and the version of it the instance runs.
 */
@FunctionalInterface
public interface JoinWaits {

    JoinWait forJoin(ChoreographyMessage branch, String joinStep);

    /** The same wait in every flow. */
    static JoinWaits fixed(int expectedBranches, Duration timeout) {
        var wait = new JoinWait(expectedBranches, timeout);
        return (branch, joinStep) -> wait;
    }
}
