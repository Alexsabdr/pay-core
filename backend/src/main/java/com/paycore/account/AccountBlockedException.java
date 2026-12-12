package com.paycore.account;

public class AccountBlockedException extends RuntimeException {

    public AccountBlockedException(String accountNumber) {
        super("Счёт заблокирован: " + accountNumber);
    }
}
