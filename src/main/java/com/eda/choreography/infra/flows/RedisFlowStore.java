package com.eda.choreography.infra.flows;

import java.util.Objects;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeSet;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Flows in Redis: one hash from name to the current BPMN, and one from name and version to every
 * BPMN ever saved. Every engine process reads the same flows: the one that takes uploads and the
 * ones that run steps.
 */
public class RedisFlowStore implements FlowStore {

    static final String KEY = "choreography:flows";
    static final String VERSIONS = "choreography:flow-versions";

    private final StringRedisTemplate redis;

    public RedisFlowStore(StringRedisTemplate redis) {
        this.redis = Objects.requireNonNull(redis, "redis");
    }

    @Override
    public void save(String name, String bpmn) {
        // A flow saved before versions were kept: keep it too, as instances of it may still run.
        find(name).ifPresent(current -> redis.opsForHash().putIfAbsent(VERSIONS, versionKey(name, FlowVersion.of(current)), current));
        redis.opsForHash().put(VERSIONS, versionKey(name, FlowVersion.of(bpmn)), bpmn);
        redis.opsForHash().put(KEY, name, bpmn);
    }

    @Override
    public Optional<String> find(String name) {
        return Optional.ofNullable((String) redis.opsForHash().get(KEY, name));
    }

    @Override
    public Optional<String> find(String name, String version) {
        return Optional.ofNullable((String) redis.opsForHash().get(VERSIONS, versionKey(name, version)));
    }

    /** Flow names hold no '@' (see {@link Flows}), so the key reads back unambiguously. */
    private static String versionKey(String name, String version) {
        return name + '@' + version;
    }

    @Override
    public SortedSet<String> names() {
        var names = new TreeSet<String>();
        redis.opsForHash().keys(KEY).forEach(name -> names.add((String) name));
        return names;
    }
}
