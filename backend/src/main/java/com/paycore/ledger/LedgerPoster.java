package com.paycore.ledger;

import com.paycore.account.Account;
import com.paycore.transfer.Transfer;
import java.time.Instant;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The only place where balances change. Both accounts must already be locked by the caller.
 * Writes two entries that sum to zero, so money is never created or lost inside the bank.
 */
@Component
public class LedgerPoster {

    private final LedgerRepository entries;

    public LedgerPoster(LedgerRepository entries) {
        this.entries = entries;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void post(Transfer transfer, Account from, Account to, boolean fromReserve, Instant at) {
        long amount = transfer.getAmount();
        if (fromReserve) {
            from.debitReserved(amount);
        } else {
            from.debit(amount);
        }
        to.credit(amount);
        entries.save(new LedgerEntry(transfer.getId(), from.getId(), -amount, from.getBalance(), at));
        entries.save(new LedgerEntry(transfer.getId(), to.getId(), amount, to.getBalance(), at));
    }
}
