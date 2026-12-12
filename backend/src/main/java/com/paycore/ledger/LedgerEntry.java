package com.paycore.ledger;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One side of a posting. Entries are never updated or deleted: a mistake is fixed by a new transfer. */
@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transfer_id", nullable = false, updatable = false)
    private UUID transferId;

    @Column(name = "account_id", nullable = false, updatable = false)
    private Long accountId;

    /** Negative for the sender, positive for the recipient. */
    @Column(name = "amount_minor", nullable = false, updatable = false)
    private long amount;

    @Column(name = "balance_after", nullable = false, updatable = false)
    private long balanceAfter;

    @Column(name = "posted_at", nullable = false, updatable = false)
    private Instant postedAt;

    protected LedgerEntry() {}

    public LedgerEntry(UUID transferId, Long accountId, long amount, long balanceAfter, Instant postedAt) {
        this.transferId = transferId;
        this.accountId = accountId;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.postedAt = postedAt;
    }

    public Long getId() { return id; }
    public UUID getTransferId() { return transferId; }
    public Long getAccountId() { return accountId; }
    public long getAmount() { return amount; }
    public long getBalanceAfter() { return balanceAfter; }
    public Instant getPostedAt() { return postedAt; }
}
