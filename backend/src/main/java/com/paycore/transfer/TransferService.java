package com.paycore.transfer;

import com.paycore.account.Account;
import com.paycore.account.AccountKind;
import com.paycore.account.AccountNotFoundException;
import com.paycore.account.AccountRepository;
import com.paycore.account.InsufficientFundsException;
import com.paycore.risk.RiskAssessment;
import com.paycore.risk.RiskEngine;
import com.paycore.risk.RiskFeatureCollector;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Orchestrates a transfer: validate, score, then one short transaction depending on the decision.
 * Deliberately not @Transactional itself: the HTTP call to the scoring service must not hold locks.
 */
@Service
public class TransferService {

    private final AccountRepository accounts;
    private final RiskFeatureCollector features;
    private final RiskEngine risk;
    private final TransferPosting posting;
    private final Clock clock;

    public TransferService(
            AccountRepository accounts,
            RiskFeatureCollector features,
            RiskEngine risk,
            TransferPosting posting,
            Clock clock) {
        this.accounts = accounts;
        this.features = features;
        this.risk = risk;
        this.posting = posting;
        this.clock = clock;
    }

    public Transfer transfer(long userId, TransferCommand command) {
        Account from = accounts.findById(command.fromAccountId())
                .filter(a -> a.isOwnedBy(userId))
                .orElseThrow(() -> new AccountNotFoundException("#" + command.fromAccountId()));
        Account to = accounts.findByNumber(command.toAccountNumber())
                .filter(a -> a.getKind() == AccountKind.CLIENT)
                .orElseThrow(() -> new AccountNotFoundException(command.toAccountNumber()));
        validate(from, to, command.amountMinor());

        Transfer transfer = new Transfer(
                from.getId(), to.getId(), command.amountMinor(), from.getCurrency(),
                blankToNull(command.description()), TransferKind.P2P, userId, clock.instant());
        RiskAssessment assessment = risk.assess(features.collect(from, to, command.amountMinor()));
        return switch (assessment.decision()) {
            case ALLOW -> posting.complete(transfer, assessment);
            case REVIEW -> posting.hold(transfer, assessment);
            case DECLINE -> posting.declineByRisk(transfer, assessment);
        };
    }

    public Transfer approve(UUID id, long adminId, String note) {
        return posting.approve(id, adminId, note);
    }

    public Transfer reject(UUID id, long adminId, String note) {
        return posting.reject(id, adminId, note);
    }

    /** Early checks for a clear error message; they are repeated under the lock where it matters. */
    private static void validate(Account from, Account to, long amount) {
        if (from.getId().equals(to.getId())) throw new TransferRejectedException("Нельзя перевести на тот же счёт");
        if (!from.getCurrency().equals(to.getCurrency())) {
            throw new TransferRejectedException("Валюта счетов не совпадает: %s и %s"
                    .formatted(from.getCurrency(), to.getCurrency()));
        }
        from.ensureActive();
        to.ensureActive();
        if (from.available() < amount) throw new InsufficientFundsException(from.getNumber(), from.available(), amount);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
