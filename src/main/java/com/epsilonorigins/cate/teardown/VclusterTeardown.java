package com.epsilonorigins.cate.teardown;

import com.epsilonorigins.cate.config.CateProperties;
import io.fabric8.kubernetes.client.KubernetesClient;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Tears down a runtime cluster by deleting the host namespace where its
 * vcluster lives. Namespace deletion cascades to the StatefulSet, PVCs,
 * Service, Secrets, and RBAC resources created by the vcluster Helm chart.
 */
@Component
public class VclusterTeardown implements ClusterTeardown {

    private static final Logger log = LoggerFactory.getLogger(VclusterTeardown.class);

    private final KubernetesClient hostClient;
    private final CateProperties props;

    public VclusterTeardown(KubernetesClient hostClient, CateProperties props) {
        this.hostClient = hostClient;
        this.props = props;
    }

    @Override
    public void teardown(String hostNamespace) {
        if (hostNamespace == null || hostNamespace.isBlank()) {
            return;
        }
        log.info("Tearing down runtime cluster in namespace {}", hostNamespace);
        var resource = hostClient.namespaces().withName(hostNamespace);
        if (resource.get() == null) {
            return;
        }
        resource.delete();
        try {
            resource.waitUntilCondition(ns -> ns == null, props.teardown().timeoutSeconds(), TimeUnit.SECONDS);
        } catch (RuntimeException e) {
            throw new TeardownException("Namespace " + hostNamespace + " did not finish terminating", e);
        }
    }
}
