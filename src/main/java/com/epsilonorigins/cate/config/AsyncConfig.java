package com.epsilonorigins.cate.config;

import java.util.concurrent.Executor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class AsyncConfig {

    @Bean(name = "runExecutor")
    public Executor runExecutor(CateProperties props) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(props.async().corePoolSize());
        executor.setMaxPoolSize(props.async().maxPoolSize());
        executor.setQueueCapacity(props.async().queueCapacity());
        executor.setThreadNamePrefix("run-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        return executor;
    }
}
