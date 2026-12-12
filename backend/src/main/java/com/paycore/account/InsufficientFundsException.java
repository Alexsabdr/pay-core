package com.paycore.account;

public class InsufficientFundsException extends RuntimeException {

    public InsufficientFundsException(String accountNumber, long available, long requested) {
        super("На счёте %s недостаточно средств: доступно %d, нужно %d (в копейках)"
                .formatted(accountNumber, available, requested));
    }
}
