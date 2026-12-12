package com.paycore.outbox;

import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class OutboxConfig {

    @Bean
    EventSink eventSink(OutboxProperties properties, RestClient.Builder builder) {
        if (properties.webhookUrl() == null || properties.webhookUrl().isBlank()) {
            return new LoggingSink();
        }
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return new WebhookSink(builder.requestFactory(factory).build(), properties.webhookUrl(), properties.webhookSecret());
    }
}
