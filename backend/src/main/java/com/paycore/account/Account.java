package com.paycore.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

/**
 * A money account. The balance is changed only by {@link com.paycore.ledger.LedgerPoster} together with
 * ledger entries, so it always equals the sum of the account's entries (see the reconciliation report).
 */
@Entity
@Table(name = "accounts")
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_number", nullable = false, unique = true)
    private String number;

    @Column(name = "owner_id")
    private Long ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountKind kind;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String currency;

    @Column(name = "balance_minor", nullable = false)
    private long balance;

    @Column(name = "reserved_minor", nullable = false)
    private long reserved;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AccountStatus status;

    @Version
    private long version;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    protected Account() {}

    public Account(String number, Long ownerId, String title, String currency, Instant openedAt) {
        this.number = number;
        this.ownerId = ownerId;
        this.kind = AccountKind.CLIENT;
        this.title = title;
        this.currency = currency;
        this.status = AccountStatus.ACTIVE;
        this.openedAt = openedAt;
    }

    /** Money that can be spent right now: the balance minus what is held for transfers under review. */
    public long available() {
        return balance - reserved;
    }

    public boolean isOwnedBy(long userId) {
        return ownerId != null && ownerId == userId;
    }

    public void ensureActive() {
        if (status != AccountStatus.ACTIVE) throw new AccountBlockedException(number);
    }

    public void debit(long amount) {
        requirePositive(amount);
        if (kind == AccountKind.CLIENT && available() < amount) {
            throw new InsufficientFundsException(number, available(), amount);
        }
        balance -= amount;
    }

    /** Spends money that was reserved earlier: the check was already done when it was reserved. */
    public void debitReserved(long amount) {
        requirePositive(amount);
        if (reserved < amount) throw new IllegalStateException("Reserve is smaller than the amount on " + number);
        reserved -= amount;
        balance -= amount;
    }

    public void credit(long amount) {
        requirePositive(amount);
        balance += amount;
    }

    public void reserve(long amount) {
        requirePositive(amount);
        if (available() < amount) throw new InsufficientFundsException(number, available(), amount);
        reserved += amount;
    }

    public void release(long amount) {
        requirePositive(amount);
        if (reserved < amount) throw new IllegalStateException("Reserve is smaller than the amount on " + number);
        reserved -= amount;
    }

    public void block() {
        status = AccountStatus.BLOCKED;
    }

    public void unblock() {
        status = AccountStatus.ACTIVE;
    }

    private static void requirePositive(long amount) {
        if (amount <= 0) throw new IllegalArgumentException("Amount must be positive: " + amount);
    }

    public Long getId() { return id; }
    public String getNumber() { return number; }
    public Long getOwnerId() { return ownerId; }
    public AccountKind getKind() { return kind; }
    public String getTitle() { return title; }
    public String getCurrency() { return currency; }
    public long getBalance() { return balance; }
    public long getReserved() { return reserved; }
    public AccountStatus getStatus() { return status; }
    public Instant getOpenedAt() { return openedAt; }
}
