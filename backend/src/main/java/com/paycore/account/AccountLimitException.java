package com.paycore.account;

public class AccountLimitException extends RuntimeException {

    public AccountLimitException(int limit) {
        super("Можно открыть не больше %d счетов".formatted(limit));
    }
}
