package com.kraken;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@EnableScheduling
@EnableCaching
@SpringBootApplication(
        exclude = {
                SecurityAutoConfiguration.class,
                UserDetailsServiceAutoConfiguration.class
        }
)
@ComponentScan(basePackages = {"com.kraken", "com.sqai", "com.performance"})
@EnableJpaRepositories(basePackages = {"com.kraken", "com.sqai", "com.performance"})
@EntityScan(basePackages = {"com.kraken", "com.sqai", "com.performance"})
public class KrakenHydraApplication {
    public static void main(String[] args) {
        SpringApplication.run(KrakenHydraApplication.class, args);
    }
}
