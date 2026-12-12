package com.paycore.idempotency;

public class IdempotencyKeyReusedException extends RuntimeException {

    public IdempotencyKeyReusedException() {
        super("Этот Idempotency-Key уже использован для другого запроса");
    }
}
