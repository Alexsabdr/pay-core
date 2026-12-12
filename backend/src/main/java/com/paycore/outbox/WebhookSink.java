package com.paycore.outbox;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

/**
 * Posts events to a partner URL. The body is signed with HMAC-SHA256 so the receiver can check that it
 * came from us and was not changed; the event id lets the receiver drop duplicates after our retries.
 */
public class WebhookSink implements EventSink {

    private final RestClient http;
    private final String url;
    private final byte[] secret;

    public WebhookSink(RestClient http, String url, String secret) {
        this.http = http;
        this.url = url;
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public void deliver(OutboxEvent event) {
        http.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Event-Id", String.valueOf(event.getId()))
                .header("X-Event-Type", event.getType())
                .header("X-Signature", "sha256=" + sign(event.getPayload()))
                .body(event.getPayload())
                .retrieve()
                .toBodilessEntity();
    }

    String sign(String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC is not available", e);
        }
    }
}
