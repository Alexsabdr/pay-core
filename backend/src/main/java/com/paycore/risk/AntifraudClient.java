package com.paycore.risk;

import java.util.List;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** HTTP client of the Python scoring service. Short timeouts: a payment must not hang on scoring. */
public class AntifraudClient {

    public record Score(double score, List<String> reasons) {}

    private final RestClient http;

    public AntifraudClient(RestClient.Builder builder, AntifraudProperties properties) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.timeout());
        factory.setReadTimeout(properties.timeout());
        this.http = builder.baseUrl(properties.url()).requestFactory(factory).build();
    }

    public Score score(RiskFeatures features) {
        return http.post().uri("/api/v1/score").body(features).retrieve().body(Score.class);
    }
}
