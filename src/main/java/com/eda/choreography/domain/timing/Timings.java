package com.eda.choreography.domain.timing;

/**
 * Where timing events go. Recording must never slow a step down or fail it: an adapter sends
 * without waiting and drops what it cannot send.
 */
@FunctionalInterface
public interface Timings {

    /** Records nothing; timing is off. */
    Timings NONE = timing -> {};

    void record(Timing timing);
}
