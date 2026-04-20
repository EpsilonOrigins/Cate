package com.epsilonorigins.cate.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "cate")
public record CateProperties(
        String hostNamespacePrefix,
        Vcluster vcluster,
        Deploy deploy,
        Teardown teardown,
        Run run,
        Async async) {

    public record Vcluster(String chart, String repo, String version, long readyTimeoutSeconds) {}

    public record Deploy(long readyTimeoutSeconds) {}

    public record Teardown(long timeoutSeconds) {}

    public record Run(long ttlDefaultSeconds) {}

    public record Async(int corePoolSize, int maxPoolSize, int queueCapacity) {}
}
