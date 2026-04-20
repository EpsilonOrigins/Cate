package com.epsilonorigins.cate.cluster;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class VclusterProvisionerTest {

    @Test
    void rewriteServerSwapsServerUrl() {
        String kubeconfig = """
                apiVersion: v1
                kind: Config
                clusters:
                  - name: vcluster
                    cluster:
                      server: https://old-host:9443
                      certificate-authority-data: abc
                contexts:
                  - name: default
                    context:
                      cluster: vcluster
                      user: default
                current-context: default
                users:
                  - name: default
                    user:
                      token: t
                """;
        String rewritten = VclusterProvisioner.rewriteServer(kubeconfig, "https://vcluster.cate-run-x.svc:443");
        assertThat(rewritten).contains("https://vcluster.cate-run-x.svc:443");
        assertThat(rewritten).doesNotContain("https://old-host:9443");
    }
}
