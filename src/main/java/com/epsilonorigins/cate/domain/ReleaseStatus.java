package com.epsilonorigins.cate.domain;

import java.time.Instant;

public record ReleaseStatus(
        String name,
        String chart,
        String version,
        ReleaseState state,
        Integer revision,
        String message,
        Instant updatedAt) {

    public static ReleaseStatus pending(String name, String chart, String version) {
        return new ReleaseStatus(name, chart, version, ReleaseState.PENDING, null, null, Instant.now());
    }

    public ReleaseStatus withState(ReleaseState newState, Integer revision, String message) {
        return new ReleaseStatus(name, chart, version, newState, revision, message, Instant.now());
    }
}
