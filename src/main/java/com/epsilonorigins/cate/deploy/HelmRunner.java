package com.epsilonorigins.cate.deploy;

import java.nio.file.Path;
import java.util.Map;

/**
 * Thin abstraction over the helm-java library. Lets us swap real Helm calls
 * for a stub in unit tests, and keeps call sites declarative.
 */
public interface HelmRunner {

    record InstallRequest(
            String releaseName,
            String chart,
            String version,
            String repo,
            String namespace,
            Map<String, Object> values,
            Path kubeConfigFile,
            long waitTimeoutSeconds) {}

    record InstallResult(String releaseName, int revision, String status, String notes) {}

    InstallResult install(InstallRequest request);

    void uninstall(String releaseName, String namespace, Path kubeConfigFile);
}
