package com.paycore.account;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Locks accounts for a money movement.
 *
 * <p>Two transfers A→B and B→A running at the same time would deadlock if each locked its own sender first.
 * Locking always in ascending id order makes the second one simply wait for the first.
 */
@Component
public class AccountLocks {

    private final AccountRepository accounts;

    public AccountLocks(AccountRepository accounts) {
        this.accounts = accounts;
    }

    public record Pair(Account from, Account to) {}

    @Transactional(propagation = Propagation.MANDATORY)
    public Pair lock(long fromId, long toId) {
        Account first = lockOne(Math.min(fromId, toId));
        Account second = lockOne(Math.max(fromId, toId));
        return fromId < toId ? new Pair(first, second) : new Pair(second, first);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Account lockOne(long id) {
        return accounts.findByIdForUpdate(id).orElseThrow(() -> new AccountNotFoundException("#" + id));
    }
}
