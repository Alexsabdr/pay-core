package com.paycore.risk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Pins the JSON contract with the Python service: snake_case fields, extra response fields ignored. */
class AntifraudClientTest {

    @Test
    void sendsSnakeCaseFeaturesAndReadsTheScore() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://scoring/api/v1/score"))
                .andExpect(content().json("""
                        {"amount_minor":250000,"available_minor":8000000,"account_age_days":900,
                         "transfers_last_hour":0,"amount_day_minor":0,"average_amount_minor":300000.0,
                         "new_recipient":false,"hour_of_day":14}
                        """, true))
                .andRespond(withSuccess("""
                        {"score":0.12,"reasons":["Ночной перевод"],"rules_score":0.15,
                         "model_score":0.09,"model_version":"hgb"}
                        """, MediaType.APPLICATION_JSON));

        AntifraudClient.Score score = new AntifraudClient(builder.baseUrl("http://scoring").build())
                .score(new RiskFeatures(250_000, 8_000_000, 900, 0, 0, 300_000, false, 14));

        assertThat(score.score()).isEqualTo(0.12);
        assertThat(score.reasons()).containsExactly("Ночной перевод");
        server.verify();
    }
}
