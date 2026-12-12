package com.paycore.account;

/** Also thrown for someone else's account, so the API never confirms that a foreign account exists. */
public class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException(String reference) {
        super("Счёт не найден: " + reference);
    }
}
