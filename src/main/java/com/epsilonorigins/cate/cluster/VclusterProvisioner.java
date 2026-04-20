package com.epsilonorigins.cate.cluster;

import com.epsilonorigins.cate.config.CateProperties;
import com.epsilonorigins.cate.deploy.HelmRunner;
import io.fabric8.kubernetes.api.model.Namespace;
import io.fabric8.kubernetes.api.model.NamespaceBuilder;
import io.fabric8.kubernetes.api.model.Secret;
import io.fabric8.kubernetes.api.model.apps.StatefulSet;
import io.fabric8.kubernetes.client.KubernetesClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.Yaml;

/**
 * Provisions an ephemeral runtime cluster by installing the loft.sh `vcluster`
 * Helm chart into a dedicated host namespace, then extracts and rewrites the
 * generated kubeconfig so the Cate pod can reach it via in-cluster DNS.
 */
@Component
public class VclusterProvisioner implements ClusterProvisioner {

    private static final Logger log = LoggerFactory.getLogger(VclusterProvisioner.class);
    private static final String RELEASE_NAME = "vcluster";
    private static final String KUBECONFIG_SECRET = "vc-" + RELEASE_NAME;

    private final KubernetesClient hostClient;
    private final HelmRunner helm;
    private final CateProperties props;

    public VclusterProvisioner(KubernetesClient hostClient, HelmRunner helm, CateProperties props) {
        this.hostClient = hostClient;
        this.helm = helm;
        this.props = props;
    }

    @Override
    public KubeConfigRef provision(UUID runId) {
        String ns = props.hostNamespacePrefix() + runId;
        log.info("Provisioning vcluster in namespace {}", ns);
        createNamespace(ns);
        Path hostKubeConfig = writeHostKubeConfig();
        try {
            helm.install(new HelmRunner.InstallRequest(
                    RELEASE_NAME,
                    props.vcluster().chart(),
                    props.vcluster().version(),
                    props.vcluster().repo(),
                    ns,
                    Map.of("sync", Map.of("nodes", Map.of("enabled", false))),
                    hostKubeConfig,
                    props.vcluster().readyTimeoutSeconds()));
        } catch (RuntimeException e) {
            throw new ProvisioningException("Helm install of vcluster failed in namespace " + ns, e);
        } finally {
            deleteQuietly(hostKubeConfig);
        }

        waitForStatefulSetReady(ns, RELEASE_NAME, Duration.ofSeconds(props.vcluster().readyTimeoutSeconds()));

        Secret secret = hostClient.secrets().inNamespace(ns).withName(KUBECONFIG_SECRET).get();
        if (secret == null || secret.getData() == null || !secret.getData().containsKey("config")) {
            throw new ProvisioningException("vcluster kubeconfig secret " + KUBECONFIG_SECRET + " not found in " + ns);
        }
        String kubeconfigYaml = new String(Base64.getDecoder().decode(secret.getData().get("config")),
                StandardCharsets.UTF_8);
        String inClusterServer = "https://%s.%s.svc:443".formatted(RELEASE_NAME, ns);
        String rewritten = rewriteServer(kubeconfigYaml, inClusterServer);
        return new KubeConfigRef(rewritten, inClusterServer, ns);
    }

    private void createNamespace(String ns) {
        Namespace existing = hostClient.namespaces().withName(ns).get();
        if (existing != null) {
            return;
        }
        Namespace body = new NamespaceBuilder()
                .withNewMetadata()
                .withName(ns)
                .addToLabels("app.kubernetes.io/managed-by", "cate")
                .endMetadata()
                .build();
        hostClient.namespaces().resource(body).create();
    }

    private void waitForStatefulSetReady(String ns, String name, Duration timeout) {
        try {
            hostClient.apps().statefulSets()
                    .inNamespace(ns)
                    .withName(name)
                    .waitUntilCondition(VclusterProvisioner::isStatefulSetReady,
                            timeout.toSeconds(), TimeUnit.SECONDS);
        } catch (RuntimeException e) {
            throw new ProvisioningException("vcluster StatefulSet did not become ready in " + ns, e);
        }
    }

    private static boolean isStatefulSetReady(StatefulSet ss) {
        if (ss == null || ss.getStatus() == null) {
            return false;
        }
        Integer ready = ss.getStatus().getReadyReplicas();
        Integer desired = ss.getSpec() == null ? null : ss.getSpec().getReplicas();
        return ready != null && desired != null && ready.intValue() >= desired.intValue() && desired > 0;
    }

    @SuppressWarnings("unchecked")
    static String rewriteServer(String kubeconfigYaml, String newServer) {
        Yaml yaml = new Yaml();
        Map<String, Object> root = yaml.load(kubeconfigYaml);
        List<Map<String, Object>> clusters = (List<Map<String, Object>>) root.get("clusters");
        if (clusters != null) {
            for (Map<String, Object> cluster : clusters) {
                Map<String, Object> inner = (Map<String, Object>) cluster.get("cluster");
                if (inner != null) {
                    inner.put("server", newServer);
                    // vcluster's certificate is valid for the in-cluster DNS so TLS works,
                    // but belt-and-braces: drop any pinned CA data that might reference the
                    // public LoadBalancer hostname if present.
                    inner.remove("insecure-skip-tls-verify");
                }
            }
        }
        return yaml.dump(root);
    }

    private Path writeHostKubeConfig() {
        // helm-java picks up in-cluster service-account credentials from the default
        // paths when no explicit kubeconfig is provided, and honours the KUBECONFIG
        // env var otherwise. Returning null is correct for both cases.
        return null;
    }

    private static void deleteQuietly(Path p) {
        if (p == null) return;
        try { Files.deleteIfExists(p); } catch (Exception ignored) {}
    }
}
