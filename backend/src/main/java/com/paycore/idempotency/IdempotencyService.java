package com.paycore.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Makes a POST safe to retry. The client sends an Idempotency-Key; the first request claims it in its own
 * transaction (the unique index decides who wins a race), does the work and stores the response.
 * A retry with the same key and body gets the stored response; the work is not done twice.
 */
@Service
public class IdempotencyService {

    static final Duration RETENTION = Duration.ofHours(24);

    public record Response(int status, String body, boolean replayed) {}

    private final IdempotencyRepository records;
    private final TransactionTemplate newTx;
    private final ObjectMapper json;
    private final Clock clock;

    public IdempotencyService(
            IdempotencyRepository records, PlatformTransactionManager txManager, ObjectMapper json, Clock clock) {
        this.records = records;
        this.json = json;
        this.clock = clock;
        this.newTx = new TransactionTemplate(txManager);
        this.newTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public Response execute(long userId, String key, Object request, int successStatus, Supplier<Object> work) {
        String hash = hash(request);
        Long claimId;
        try {
            claimId = newTx.execute(s -> records.saveAndFlush(new IdempotencyRecord(userId, key, hash, clock.instant())).getId());
        } catch (DataIntegrityViolationException alreadyClaimed) {
            return replay(userId, key, hash);
        }
        try {
            String body = toJson(work.get());
            newTx.executeWithoutResult(s -> records.findById(claimId).orElseThrow().completed(successStatus, body));
            return new Response(successStatus, body, false);
        } catch (RuntimeException e) {
            // Nothing was done (the work is atomic), so free the key: the client may fix the cause and retry.
            newTx.executeWithoutResult(s -> records.deleteById(claimId));
            throw e;
        }
    }

    private Response replay(long userId, String key, String hash) {
        IdempotencyRecord existing = records.find(userId, key).orElseThrow(RequestInProgressException::new);
        if (!existing.getRequestHash().equals(hash)) throw new IdempotencyKeyReusedException();
        if (!existing.isCompleted()) throw new RequestInProgressException();
        return new Response(existing.getResponseStatus(), existing.getResponseBody(), true);
    }

    @Scheduled(fixedDelayString = "PT1H")
    public void purgeExpired() {
        newTx.executeWithoutResult(s -> records.deleteOlderThan(clock.instant().minus(RETENTION)));
    }

    private String hash(Object request) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(toJson(request).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private String toJson(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException(e);
        }
    }
}
