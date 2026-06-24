package com.sqai.krakenassistant.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestTemplate;

import java.util.concurrent.ThreadPoolExecutor;

@Configuration
public class KrakenAssistantAsyncConfig {

    private static final Logger log = LoggerFactory.getLogger(KrakenAssistantAsyncConfig.class);

    @Value("${kraken-assistant.thread-pool.core-size:4}")
    private int coreSize;

    @Value("${kraken-assistant.thread-pool.max-size:8}")
    private int maxSize;

    @Value("${kraken-assistant.thread-pool.queue-capacity:20}")
    private int queueCapacity;

    @Value("${kraken-assistant.thread-pool.keep-alive-seconds:60}")
    private int keepAliveSeconds;

    @Value("${kraken-assistant.ai.timeout-ms:30000}")
    private int aiTimeoutMs;

    /**
     * RestTemplate dedicado para FEAT-14 — NO reutiliza el @Primary de AppConfig
     * para evitar interferir con timeouts del resto del sistema (D-T-F aislado).
     */
    @Bean(name = "krakenAssistantRestTemplate")
    public RestTemplate krakenAssistantRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(aiTimeoutMs);
        factory.setReadTimeout(aiTimeoutMs);
        return new RestTemplate(factory);
    }

    @Bean(name = "krakenAssistantThreadPool")
    public ThreadPoolTaskExecutor krakenAssistantThreadPool() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(queueCapacity);
        // D-T-T: recicla threads idle para que crashes no saturen el pool (R-09)
        executor.setAllowCoreThreadTimeOut(true);
        executor.setKeepAliveSeconds(keepAliveSeconds);
        executor.setThreadNamePrefix("kraken-assistant-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        // Captura global de uncaught exceptions: el slot se libera y el error queda en logs
        executor.setTaskDecorator(runnable -> () -> {
            try {
                runnable.run();
            } catch (Throwable t) {
                log.error("Uncaught exception in kraken-assistant thread pool", t);
                throw t;
            }
        });
        executor.initialize();
        return executor;
    }
}