package com.epsilonorigins.cate.orchestration;

import com.epsilonorigins.cate.web.dto.HelmReleaseSpec;
import java.util.List;

public record RunSpec(String name, long ttlSeconds, List<HelmReleaseSpec> releases) {}
