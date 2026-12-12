package com.paycore.risk;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Turns a score into a decision. If the scoring service is off or fails, the payment is not blocked:
 * small amounts go through, larger ones wait for an analyst. Fail-open for everything would let fraud
 * through during an outage; fail-closed for everything would stop all payments.
 */
@Service
public class RiskEngine {

    private static final Logger log = LoggerFactory.getLogger(RiskEngine.class);

    private final Optional<AntifraudClient> client;
    private final AntifraudProperties properties;

    public RiskEngine(Optional<AntifraudClient> client, AntifraudProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    public RiskAssessment assess(RiskFeatures features) {
        if (client.isEmpty()) return fallback(features, "Антифрод отключён");
        try {
            AntifraudClient.Score score = client.get().score(features);
            return new RiskAssessment(score.score(), score.reasons(), decide(score.score()), false);
        } catch (RuntimeException e) {
            log.warn("Scoring failed, using the fallback rule: {}", e.getMessage());
            return fallback(features, "Сервис антифрода недоступен");
        }
    }

    RiskDecision decide(double score) {
        if (score >= properties.declineThreshold()) return RiskDecision.DECLINE;
        if (score >= properties.reviewThreshold()) return RiskDecision.REVIEW;
        return RiskDecision.ALLOW;
    }

    private RiskAssessment fallback(RiskFeatures features, String why) {
        List<String> reasons = new ArrayList<>();
        boolean large = features.amountMinor() > properties.fallbackLimitMinor();
        if (large) reasons.add(why + ", сумма выше лимита без проверки");
        return new RiskAssessment(large ? properties.reviewThreshold() : 0, reasons,
                large ? RiskDecision.REVIEW : RiskDecision.ALLOW, true);
    }
}
