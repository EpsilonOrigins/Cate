package com.epsilonorigins.cate;

import com.epsilonorigins.cate.deploy.HelmRunner;
import io.fabric8.kubernetes.client.KubernetesClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

@SpringBootTest
class CateApplicationTests {

    @MockBean HelmRunner helmRunner;
    @MockBean KubernetesClient kubernetesClient;

    @Test
    void contextLoads() {
    }
}
