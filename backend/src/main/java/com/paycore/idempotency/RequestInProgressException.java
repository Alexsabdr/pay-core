package com.paycore.idempotency;

public class RequestInProgressException extends RuntimeException {

    public RequestInProgressException() {
        super("Запрос с этим Idempotency-Key ещё выполняется, повторите позже");
    }
}
