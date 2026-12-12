package com.paycore.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class WebhookSinkTest {

    @Test
    void signsTheBodyWithHmacSha256() {
        WebhookSink sink = new WebhookSink(RestClient.create(), "http://partner", "key");
        // Reference value: echo -n 'The quick brown fox jumps over the lazy dog' | openssl dgst -sha256 -hmac key
        assertThat(sink.sign("The quick brown fox jumps over the lazy dog"))
                .isEqualTo("f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8");
    }
}
