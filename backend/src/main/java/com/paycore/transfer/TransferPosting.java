package com.paycore.transfer;

import com.paycore.account.Account;
import com.paycore.account.AccountLocks;
import com.paycore.ledger.LedgerPoster;
import com.paycore.outbox.OutboxWriter;
import com.paycore.risk.RiskAssessment;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Short database transactions that move money. Each one locks what it changes, re-checks the state under
 * the lock and writes its outbox event. Slow work (scoring) happens before, outside of any lock.
 */
@Component
public class TransferPosting {

    private final TransferRepository transfers;
    private final AccountLocks locks;
    private final LedgerPoster poster;
    private final OutboxWriter outbox;
    private final Clock clock;

    public TransferPosting(
            TransferRepository transfers, AccountLocks locks, LedgerPoster poster, OutboxWriter outbox, Clock clock) {
        this.transfers = transfers;
        this.locks = locks;
        this.poster = poster;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional
    public Transfer complete(Transfer transfer, RiskAssessment risk) {
        Instant now = clock.instant();
        AccountLocks.Pair pair = locks.lock(transfer.getFromAccountId(), transfer.getToAccountId());
        ensureActive(pair);
        transfer.assessed(risk.score(), risk.reasons());
        // The row must exist before its ledger entries reference it.
        transfers.saveAndFlush(transfer);
        poster.post(transfer, pair.from(), pair.to(), false, now);
        transfer.complete(now);
        return saveWithEvent(transfer, now);
    }

    @Transactional
    public Transfer hold(Transfer transfer, RiskAssessment risk) {
        Account from = locks.lockOne(transfer.getFromAccountId());
        from.ensureActive();
        from.reserve(transfer.getAmount());
        transfer.assessed(risk.score(), risk.reasons());
        return saveWithEvent(transfer, clock.instant());
    }

    @Transactional
    public Transfer declineByRisk(Transfer transfer, RiskAssessment risk) {
        Instant now = clock.instant();
        transfer.assessed(risk.score(), risk.reasons());
        transfer.decline("Отклонён автоматически: высокий риск мошенничества", now);
        return saveWithEvent(transfer, now);
    }

    /** The transfer row is locked first, so two analysts pressing "approve" at once cannot post it twice. */
    @Transactional
    public Transfer approve(UUID id, long adminId, String note) {
        Instant now = clock.instant();
        Transfer transfer = transfers.findByIdForUpdate(id).orElseThrow(() -> new TransferNotFoundException(id));
        if (transfer.getStatus() != TransferStatus.PENDING_REVIEW) {
            throw new IllegalTransferStateException(transfer.getStatus(), "одобрить");
        }
        AccountLocks.Pair pair = locks.lock(transfer.getFromAccountId(), transfer.getToAccountId());
        poster.post(transfer, pair.from(), pair.to(), true, now);
        transfer.complete(now);
        transfer.reviewedBy(adminId, note);
        return saveWithEvent(transfer, now);
    }

    @Transactional
    public Transfer reject(UUID id, long adminId, String note) {
        Instant now = clock.instant();
        Transfer transfer = transfers.findByIdForUpdate(id).orElseThrow(() -> new TransferNotFoundException(id));
        if (transfer.getStatus() != TransferStatus.PENDING_REVIEW) {
            throw new IllegalTransferStateException(transfer.getStatus(), "отклонить");
        }
        locks.lockOne(transfer.getFromAccountId()).release(transfer.getAmount());
        transfer.decline(note, now);
        transfer.reviewedBy(adminId, note);
        return saveWithEvent(transfer, now);
    }

    private static void ensureActive(AccountLocks.Pair pair) {
        pair.from().ensureActive();
        pair.to().ensureActive();
    }

    private Transfer saveWithEvent(Transfer transfer, Instant now) {
        Transfer saved = transfers.save(transfer);
        outbox.write(saved.getId().toString(), TransferEvent.type(saved), TransferEvent.of(saved, now));
        return saved;
    }
}
