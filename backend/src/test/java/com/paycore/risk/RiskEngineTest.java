package com.paycore.risk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

class RiskEngineTest {

    private final AntifraudProperties properties =
            new AntifraudProperties(true, "http://scoring", Duration.ofMillis(500), 0.6, 0.9, 1_000_000);

    @Test
    void mapsScoreToDecision() {
        RiskEngine engine = new RiskEngine(Optional.empty(), properties);
        assertThat(engine.decide(0.2)).isEqualTo(RiskDecision.ALLOW);
        assertThat(engine.decide(0.6)).isEqualTo(RiskDecision.REVIEW);
        assertThat(engine.decide(0.95)).isEqualTo(RiskDecision.DECLINE);
    }

    @Test
    void usesTheScoringService() {
        AntifraudClient client = mock(AntifraudClient.class);
        when(client.score(any())).thenReturn(new AntifraudClient.Score(0.93, List.of("Новый получатель")));
        RiskAssessment result = new RiskEngine(Optional.of(client), properties).assess(features(50_000));
        assertThat(result.decision()).isEqualTo(RiskDecision.DECLINE);
        assertThat(result.reasons()).containsExactly("Новый получатель");
        assertThat(result.fallback()).isFalse();
    }

    @Test
    void whenScoringIsDownSmallAmountsPass() {
        AntifraudClient client = mock(AntifraudClient.class);
        when(client.score(any())).thenThrow(new ResourceAccessException("timeout"));
        RiskAssessment result = new RiskEngine(Optional.of(client), properties).assess(features(50_000));
        assertThat(result.decision()).isEqualTo(RiskDecision.ALLOW);
        assertThat(result.fallback()).isTrue();
    }

    @Test
    void whenScoringIsDownLargeAmountsWaitForAnAnalyst() {
        AntifraudClient client = mock(AntifraudClient.class);
        when(client.score(any())).thenThrow(new ResourceAccessException("timeout"));
        RiskAssessment result = new RiskEngine(Optional.of(client), properties).assess(features(5_000_000));
        assertThat(result.decision()).isEqualTo(RiskDecision.REVIEW);
        assertThat(result.reasons()).singleElement().asString().contains("недоступен");
    }

    private static RiskFeatures features(long amount) {
        return new RiskFeatures(amount, 10_000_000, 400, 0, 0, 0, true, 14);
    }
}
