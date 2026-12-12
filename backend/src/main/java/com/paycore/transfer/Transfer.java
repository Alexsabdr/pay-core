package com.paycore.transfer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "transfers")
public class Transfer {

    @Id
    private UUID id;

    @Column(name = "from_account_id", nullable = false)
    private Long fromAccountId;

    @Column(name = "to_account_id", nullable = false)
    private Long toAccountId;

    @Column(name = "amount_minor", nullable = false)
    private long amount;

    @Column(nullable = false)
    private String currency;

    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransferKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TransferStatus status;

    @Column(name = "risk_score")
    private Double riskScore;

    @Column(name = "risk_reasons")
    private String riskReasons;

    @Column(name = "decision_note")
    private String decisionNote;

    @Column(name = "initiated_by", nullable = false)
    private Long initiatedBy;

    @Column(name = "reviewed_by")
    private Long reviewedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Version
    private long version;

    protected Transfer() {}

    public Transfer(
            Long fromAccountId,
            Long toAccountId,
            long amount,
            String currency,
            String description,
            TransferKind kind,
            Long initiatedBy,
            Instant createdAt) {
        this.id = UUID.randomUUID();
        this.fromAccountId = fromAccountId;
        this.toAccountId = toAccountId;
        this.amount = amount;
        this.currency = currency;
        this.description = description;
        this.kind = kind;
        this.initiatedBy = initiatedBy;
        this.createdAt = createdAt;
        this.status = TransferStatus.PENDING_REVIEW;
    }

    public void assessed(double score, List<String> reasons) {
        this.riskScore = score;
        this.riskReasons = reasons.isEmpty() ? null : String.join("; ", reasons);
    }

    public void complete(Instant at) {
        ensurePending("провести");
        status = TransferStatus.COMPLETED;
        completedAt = at;
    }

    public void decline(String note, Instant at) {
        ensurePending("отклонить");
        status = TransferStatus.DECLINED;
        decisionNote = note;
        completedAt = at;
    }

    public void reviewedBy(long adminId, String note) {
        this.reviewedBy = adminId;
        if (note != null && !note.isBlank()) this.decisionNote = note;
    }

    private void ensurePending(String action) {
        if (status.isFinal()) throw new IllegalTransferStateException(status, action);
    }

    public List<String> reasons() {
        return riskReasons == null ? List.of() : List.of(riskReasons.split("; "));
    }

    public UUID getId() { return id; }
    public Long getFromAccountId() { return fromAccountId; }
    public Long getToAccountId() { return toAccountId; }
    public long getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getDescription() { return description; }
    public TransferKind getKind() { return kind; }
    public TransferStatus getStatus() { return status; }
    public Double getRiskScore() { return riskScore; }
    public String getDecisionNote() { return decisionNote; }
    public Long getInitiatedBy() { return initiatedBy; }
    public Long getReviewedBy() { return reviewedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getCompletedAt() { return completedAt; }
}
