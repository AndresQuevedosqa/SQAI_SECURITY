package com.sqai.strategies.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

@Configuration
public class RiskAnalysisAsyncConfig {

    @Value("${feat10.risk.thread-pool-size:20}")
    private int threadPoolSize;

    @Bean(name = "riskAnalysisExecutor")
    public ThreadPoolTaskExecutor riskAnalysisExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(threadPoolSize);
        executor.setMaxPoolSize(threadPoolSize);
        executor.setQueueCapacity(0);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setThreadNamePrefix("risk-analysis-");
        executor.initialize();
        return executor;
    }
}
