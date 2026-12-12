package com.paycore.outbox;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("paycore.outbox")
public record OutboxProperties(
        Duration pollInterval, int batchSize, int maxAttempts, String webhookUrl, String webhookSecret) {}
