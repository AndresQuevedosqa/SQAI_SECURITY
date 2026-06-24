package com.sqai.strategies.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
public class StrategyAsyncConfig {

    @Bean(name = "strategyTaskExecutor")
    public Executor strategyTaskExecutor(@Value("${strategy.ai.thread-pool-size:5}") int threadPoolSize) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(threadPoolSize);
        executor.setMaxPoolSize(threadPoolSize);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("strategy-job-");
        executor.initialize();
        return executor;
    }
}