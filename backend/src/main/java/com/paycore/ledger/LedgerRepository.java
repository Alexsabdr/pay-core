package com.paycore.ledger;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LedgerRepository extends JpaRepository<LedgerEntry, Long> {

    /**
     * Keyset pagination: "entries older than this id". Unlike OFFSET it stays fast on deep pages
     * and does not skip or repeat rows when new entries arrive while the user scrolls.
     */
    @Query("""
            select e from LedgerEntry e
            where e.accountId = :accountId and (:beforeId is null or e.id < :beforeId)
            order by e.id desc
            """)
    List<LedgerEntry> statement(Long accountId, Long beforeId, Pageable page);

    List<LedgerEntry> findByTransferId(UUID transferId);

    @Query("select coalesce(sum(e.amount), 0) from LedgerEntry e")
    long totalOfAllEntries();

    @Query("""
            select e.accountId as accountId, sum(e.amount) as total
            from LedgerEntry e group by e.accountId
            """)
    List<AccountTotal> totalsByAccount();

    interface AccountTotal {
        Long getAccountId();

        Long getTotal();
    }
}
