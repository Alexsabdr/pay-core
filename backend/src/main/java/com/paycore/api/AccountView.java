package com.paycore.api;

import com.paycore.account.Account;
import com.paycore.account.AccountStatus;
import java.time.Instant;

public record AccountView(
        long id,
        String number,
        String title,
        String currency,
        long balanceMinor,
        long reservedMinor,
        long availableMinor,
        AccountStatus status,
        Instant openedAt) {

    static AccountView of(Account a) {
        return new AccountView(a.getId(), a.getNumber(), a.getTitle(), a.getCurrency(), a.getBalance(),
                a.getReserved(), a.available(), a.getStatus(), a.getOpenedAt());
    }
}
