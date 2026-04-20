package com.epsilonorigins.cate;

import com.epsilonorigins.cate.config.CateProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableAsync
@EnableScheduling
@EnableConfigurationProperties(CateProperties.class)
public class CateApplication {
    public static void main(String[] args) {
        SpringApplication.run(CateApplication.class, args);
    }
}
