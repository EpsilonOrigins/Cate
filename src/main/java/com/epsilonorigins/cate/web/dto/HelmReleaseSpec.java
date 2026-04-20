package com.epsilonorigins.cate.web.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.Map;

public record HelmReleaseSpec(
        @NotBlank String name,
        @NotBlank String chart,
        String version,
        String repo,
        String namespace,
        Map<String, Object> values) {

    public String effectiveNamespace() {
        return namespace == null || namespace.isBlank() ? "default" : namespace;
    }
}
