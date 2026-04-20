package com.epsilonorigins.cate.web.dto;

import com.epsilonorigins.cate.orchestration.RunSpec;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;

public record CreateRunRequest(
        @NotBlank @Pattern(regexp = "[a-z0-9]([-a-z0-9]*[a-z0-9])?", message = "must be a DNS-1123 label")
        String name,
        @PositiveOrZero long ttlSeconds,
        @NotEmpty @Valid List<HelmReleaseSpec> releases) {

    public RunSpec toSpec() {
        return new RunSpec(name, ttlSeconds, releases);
    }
}
