package com.epsilonorigins.cate.config;

import io.fabric8.kubernetes.client.ConfigBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.KubernetesClientBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class KubernetesClientConfig {

    /**
     * Fabric8 KubernetesClient pointing at the HOST cluster.
     * When running inside a pod this automatically picks up the ServiceAccount token
     * mounted at /var/run/secrets/kubernetes.io/serviceaccount. Outside a pod it falls
     * back to ~/.kube/config, which is fine for local development.
     */
    @Bean(destroyMethod = "close")
    public KubernetesClient hostKubernetesClient() {
        return new KubernetesClientBuilder()
                .withConfig(new ConfigBuilder().build())
                .build();
    }
}
