package com.paycore.risk;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class RiskConfig {

    /** Short timeouts: a payment must not hang on scoring; the engine falls back instead. */
    @Bean
    @ConditionalOnProperty(name = "paycore.antifraud.enabled", havingValue = "true")
    AntifraudClient antifraudClient(RestClient.Builder builder, AntifraudProperties properties) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.timeout());
        factory.setReadTimeout(properties.timeout());
        return new AntifraudClient(builder.baseUrl(properties.url()).requestFactory(factory).build());
    }
}
