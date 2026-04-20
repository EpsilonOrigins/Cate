package com.epsilonorigins.cate.deploy;

import com.marcnuri.helm.Helm;
import com.marcnuri.helm.InstallCommand;
import com.marcnuri.helm.Release;
import com.marcnuri.helm.UninstallCommand;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

/**
 * Default HelmRunner backed by the embedded helm-java library (com.marcnuri.helm-java).
 * No external helm or kubectl binaries are required in the container image.
 *
 * <p>Repository handling: helm-java has no direct equivalent of {@code --repo}. For a
 * classic HTTP chart repo we synthesise a short-lived repositories.yaml via
 * {@code helm repo add}, install from it, then discard the file. For OCI charts
 * (chart starts with {@code oci://}) the repo is embedded in the chart reference
 * and no repo file is needed.
 */
@Component
public class HelmJavaRunner implements HelmRunner {

    @Override
    public InstallResult install(InstallRequest request) {
        Path valuesFile = writeTempValues(request.values());
        Path repoConfig = null;
        String chartReference = request.chart();
        try {
            boolean oci = chartReference.startsWith("oci://");
            if (!oci && request.repo() != null && !request.repo().isBlank()) {
                repoConfig = Files.createTempFile("cate-repos-", ".yaml");
                String repoName = "r-" + Integer.toHexString(request.repo().hashCode());
                Helm.repo().add()
                        .withName(repoName)
                        .withUrl(URI.create(request.repo()))
                        .withRepositoryConfig(repoConfig)
                        .call();
                chartReference = repoName + "/" + chartReference;
            }

            InstallCommand cmd = Helm.install(chartReference)
                    .withName(request.releaseName())
                    .withNamespace(request.namespace())
                    .createNamespace()
                    .waitReady()
                    .withTimeout((int) request.waitTimeoutSeconds());
            if (request.version() != null && !request.version().isBlank()) {
                cmd.withVersion(request.version());
            }
            if (request.kubeConfigFile() != null) {
                cmd.withKubeConfig(request.kubeConfigFile());
            }
            if (repoConfig != null) {
                cmd.withRepositoryConfig(repoConfig);
            }
            if (valuesFile != null) {
                cmd.withValuesFile(valuesFile);
            }

            Release result = cmd.call();
            int revision = parseRevision(result.getRevision());
            return new InstallResult(
                    request.releaseName(),
                    revision,
                    result.getStatus() == null ? "deployed" : result.getStatus(),
                    result.getOutput() == null ? "" : result.getOutput());
        } catch (IOException e) {
            throw new IllegalStateException("Unable to prepare Helm install", e);
        } finally {
            deleteQuietly(valuesFile);
            deleteQuietly(repoConfig);
        }
    }

    @Override
    public void uninstall(String releaseName, String namespace, Path kubeConfigFile) {
        UninstallCommand cmd = Helm.uninstall(releaseName).withNamespace(namespace).ignoreNotFound();
        if (kubeConfigFile != null) {
            cmd.withKubeConfig(kubeConfigFile);
        }
        cmd.call();
    }

    private static int parseRevision(String revision) {
        if (revision == null || revision.isBlank()) return 1;
        try {
            return Integer.parseInt(revision.trim());
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    private static Path writeTempValues(Map<String, Object> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        try {
            Path f = Files.createTempFile("cate-values-", ".yaml");
            Files.writeString(f, new Yaml().dump(values));
            return f;
        } catch (IOException e) {
            throw new IllegalStateException("Unable to write Helm values file", e);
        }
    }

    private static void deleteQuietly(Path p) {
        if (p == null) return;
        try { Files.deleteIfExists(p); } catch (IOException ignored) {}
    }
}
