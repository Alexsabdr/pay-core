package com.paycore.risk;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("paycore.antifraud")
public record AntifraudProperties(
        boolean enabled,
        String url,
        Duration timeout,
        double reviewThreshold,
        double declineThreshold,
        long fallbackLimitMinor) {}
