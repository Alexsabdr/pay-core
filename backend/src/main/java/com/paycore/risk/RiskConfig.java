package com.paycore.risk;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RiskConfig {

    @Bean
    @ConditionalOnProperty(name = "paycore.antifraud.enabled", havingValue = "true")
    AntifraudClient antifraudClient(RestClient.Builder builder, AntifraudProperties properties) {
        return new AntifraudClient(builder, properties);
    }
}
