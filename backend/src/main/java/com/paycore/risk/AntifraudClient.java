package com.paycore.risk;

import java.util.List;
import org.springframework.web.client.RestClient;

/** HTTP client of the Python scoring service. Timeouts are set on the RestClient in {@link RiskConfig}. */
public class AntifraudClient {

    public record Score(double score, List<String> reasons) {}

    private final RestClient http;

    public AntifraudClient(RestClient http) {
        this.http = http;
    }

    public Score score(RiskFeatures features) {
        return http.post().uri("/api/v1/score").body(features).retrieve().body(Score.class);
    }
}
