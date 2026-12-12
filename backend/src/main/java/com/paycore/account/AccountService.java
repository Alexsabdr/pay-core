package com.paycore.account;

import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    static final int MAX_ACCOUNTS_PER_USER = 5;

    private final AccountRepository accounts;
    private final Clock clock;

    public AccountService(AccountRepository accounts, Clock clock) {
        this.accounts = accounts;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Account> accountsOf(long userId) {
        return accounts.findByOwnerIdOrderById(userId);
    }

    @Transactional(readOnly = true)
    public Account ownAccount(long userId, long accountId) {
        return accounts.findById(accountId)
                .filter(a -> a.isOwnedBy(userId))
                .orElseThrow(() -> new AccountNotFoundException("#" + accountId));
    }

    @Transactional
    public Account open(long userId, String title) {
        if (accounts.findByOwnerIdOrderById(userId).size() >= MAX_ACCOUNTS_PER_USER) {
            throw new AccountLimitException(MAX_ACCOUNTS_PER_USER);
        }
        String number;
        do {
            number = AccountNumbers.next();
        } while (accounts.findByNumber(number).isPresent());
        return accounts.save(new Account(number, userId, title, "RUB", clock.instant()));
    }

    @Transactional
    public Account setBlocked(long accountId, boolean blocked) {
        Account account = accounts.findById(accountId).orElseThrow(() -> new AccountNotFoundException("#" + accountId));
        if (account.getKind() == AccountKind.SYSTEM) throw new IllegalArgumentException("Системный счёт не блокируется");
        if (blocked) account.block(); else account.unblock();
        return account;
    }
}
