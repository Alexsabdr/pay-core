package com.paycore.transfer;

import com.paycore.account.AccountKind;
import com.paycore.account.AccountLocks;
import com.paycore.account.AccountRepository;
import com.paycore.ledger.LedgerPoster;
import com.paycore.outbox.OutboxWriter;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Money entering the bank: a transfer from the settlement account, posted like any other transfer. */
@Service
public class DepositService {

    private final AccountRepository accounts;
    private final AccountLocks locks;
    private final LedgerPoster poster;
    private final TransferRepository transfers;
    private final OutboxWriter outbox;
    private final Clock clock;

    public DepositService(
            AccountRepository accounts,
            AccountLocks locks,
            LedgerPoster poster,
            TransferRepository transfers,
            OutboxWriter outbox,
            Clock clock) {
        this.accounts = accounts;
        this.locks = locks;
        this.poster = poster;
        this.transfers = transfers;
        this.outbox = outbox;
        this.clock = clock;
    }

    @Transactional
    public Transfer deposit(long accountId, long amount, long initiatedBy, String description) {
        long settlementId = accounts.findFirstByKind(AccountKind.SYSTEM).orElseThrow().getId();
        Instant now = clock.instant();
        AccountLocks.Pair pair = locks.lock(settlementId, accountId);
        pair.to().ensureActive();
        Transfer transfer = new Transfer(settlementId, accountId, amount, pair.to().getCurrency(),
                description, TransferKind.DEPOSIT, initiatedBy, now);
        transfers.saveAndFlush(transfer);
        poster.post(transfer, pair.from(), pair.to(), false, now);
        transfer.complete(now);
        Transfer saved = transfers.save(transfer);
        outbox.write(saved.getId().toString(), TransferEvent.type(saved), TransferEvent.of(saved, now));
        return saved;
    }
}
