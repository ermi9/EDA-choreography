package com.eda.choreography.infra.flows;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * A flow's version is taken from its BPMN: the first twelve hex digits of its SHA-256. The same
 * drawing always gets the same version, in every engine process, with no counter to share.
 */
public final class FlowVersion {

    private FlowVersion() {
    }

    public static String of(String bpmn) {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(bpmn.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 6);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("every JVM has SHA-256", e);
        }
    }
}
