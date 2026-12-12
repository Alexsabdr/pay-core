package com.paycore.ledger;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.paycore.account.Account;
import com.paycore.account.AccountRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Checks the two invariants of the ledger: all entries sum to zero, and every cached balance
 * equals the sum of its account's entries. Any mismatch means a bug, not a business situation.
 */
@Service
public class ReconciliationService {

    private final LedgerRepository entries;
    private final AccountRepository accounts;

    public ReconciliationService(LedgerRepository entries, AccountRepository accounts) {
        this.entries = entries;
        this.accounts = accounts;
    }

    public record Mismatch(String accountNumber, long balance, long ledgerTotal) {}

    public record Report(long ledgerTotal, int accountsChecked, List<Mismatch> mismatches) {
        @JsonProperty
        public boolean consistent() {
            return ledgerTotal == 0 && mismatches.isEmpty();
        }
    }

    @Transactional(readOnly = true)
    public Report run() {
        Map<Long, Long> totals = entries.totalsByAccount().stream()
                .collect(Collectors.toMap(LedgerRepository.AccountTotal::getAccountId, LedgerRepository.AccountTotal::getTotal));
        List<Account> all = accounts.findAll();
        List<Mismatch> mismatches = all.stream()
                .filter(a -> a.getBalance() != totals.getOrDefault(a.getId(), 0L))
                .map(a -> new Mismatch(a.getNumber(), a.getBalance(), totals.getOrDefault(a.getId(), 0L)))
                .toList();
        return new Report(entries.totalOfAllEntries(), all.size(), mismatches);
    }
}
