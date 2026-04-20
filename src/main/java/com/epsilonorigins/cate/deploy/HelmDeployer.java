package com.epsilonorigins.cate.deploy;

import com.epsilonorigins.cate.cluster.KubeConfigRef;
import com.epsilonorigins.cate.config.CateProperties;
import com.epsilonorigins.cate.domain.ReleaseState;
import com.epsilonorigins.cate.domain.ReleaseStatus;
import com.epsilonorigins.cate.web.dto.HelmReleaseSpec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Installs the caller-supplied Helm releases into a vcluster-provided kubeconfig.
 * Each release is installed sequentially; a failure fails the run.
 */
@Component
public class HelmDeployer implements Deployer {

    private static final Logger log = LoggerFactory.getLogger(HelmDeployer.class);

    private final HelmRunner helm;
    private final CateProperties props;

    public HelmDeployer(HelmRunner helm, CateProperties props) {
        this.helm = helm;
        this.props = props;
    }

    @Override
    public List<ReleaseStatus> deploy(KubeConfigRef kubeConfig, List<HelmReleaseSpec> releases) {
        Path kubeconfigFile = writeKubeconfig(kubeConfig);
        List<ReleaseStatus> results = new ArrayList<>(releases.size());
        try {
            for (HelmReleaseSpec spec : releases) {
                ReleaseStatus status = ReleaseStatus.pending(spec.name(), spec.chart(), spec.version());
                try {
                    log.info("Installing release {} ({}) into namespace {}", spec.name(), spec.chart(),
                            spec.effectiveNamespace());
                    HelmRunner.InstallResult result = helm.install(new HelmRunner.InstallRequest(
                            spec.name(),
                            spec.chart(),
                            spec.version(),
                            spec.repo(),
                            spec.effectiveNamespace(),
                            spec.values(),
                            kubeconfigFile,
                            props.deploy().readyTimeoutSeconds()));
                    status = status.withState(ReleaseState.DEPLOYED, result.revision(), result.status());
                } catch (RuntimeException e) {
                    log.error("Helm install failed for release {}: {}", spec.name(), e.getMessage());
                    status = status.withState(ReleaseState.FAILED, null, e.getMessage());
                    results.add(status);
                    throw new DeploymentException(
                            "Release %s failed: %s".formatted(spec.name(), e.getMessage()), e, results);
                }
                results.add(status);
            }
            return results;
        } finally {
            deleteQuietly(kubeconfigFile);
        }
    }

    private static Path writeKubeconfig(KubeConfigRef ref) {
        try {
            Path f = Files.createTempFile("cate-guest-kubeconfig-", ".yaml");
            Files.writeString(f, ref.yaml());
            return f;
        } catch (IOException e) {
            throw new IllegalStateException("Unable to materialise guest kubeconfig", e);
        }
    }

    private static void deleteQuietly(Path p) {
        if (p == null) return;
        try { Files.deleteIfExists(p); } catch (IOException ignored) {}
    }
}
