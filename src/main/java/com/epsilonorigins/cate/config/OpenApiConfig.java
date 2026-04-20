package com.epsilonorigins.cate.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI cateOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("Cate — Ephemeral Kubernetes Cluster Manager")
                .description("Creates vcluster runtime clusters, deploys Helm charts, tears them down.")
                .version("v1"));
    }
}
