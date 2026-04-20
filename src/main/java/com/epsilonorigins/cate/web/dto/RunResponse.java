package com.epsilonorigins.cate.web.dto;

import com.epsilonorigins.cate.domain.ReleaseStatus;
import com.epsilonorigins.cate.domain.Run;
import com.epsilonorigins.cate.domain.RunPhase;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RunResponse(
        UUID id,
        String name,
        RunPhase phase,
        String hostNamespace,
        String error,
        long ttlSeconds,
        Instant createdAt,
        Instant updatedAt,
        Instant readyAt,
        Instant terminatedAt,
        List<ReleaseStatus> releases) {

    public static RunResponse from(Run run, ObjectMapper mapper) {
        List<ReleaseStatus> releases = List.of();
        if (run.getReleaseStatusJson() != null && !run.getReleaseStatusJson().isBlank()) {
            try {
                releases = mapper.readValue(run.getReleaseStatusJson(),
                        new TypeReference<List<ReleaseStatus>>() {});
            } catch (Exception ignored) {
                releases = List.of();
            }
        }
        return new RunResponse(
                run.getId(),
                run.getName(),
                run.getPhase(),
                run.getHostNamespace(),
                run.getErrorMessage(),
                run.getTtlSeconds(),
                run.getCreatedAt(),
                run.getUpdatedAt(),
                run.getReadyAt(),
                run.getTerminatedAt(),
                releases);
    }
}
