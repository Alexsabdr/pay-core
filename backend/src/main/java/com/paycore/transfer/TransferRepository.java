package com.paycore.transfer;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface TransferRepository extends JpaRepository<Transfer, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Transfer t where t.id = :id")
    Optional<Transfer> findByIdForUpdate(UUID id);

    List<Transfer> findByStatusOrderByCreatedAt(TransferStatus status);

    @Query("""
            select t from Transfer t
            where t.fromAccountId in :accountIds or t.toAccountId in :accountIds
            order by t.createdAt desc
            """)
    List<Transfer> findForAccounts(List<Long> accountIds, Pageable page);

    @Query("""
            select count(t) from Transfer t
            where t.fromAccountId = :accountId and t.createdAt >= :since and t.status <> 'DECLINED'
            """)
    long countOutgoingSince(Long accountId, Instant since);

    @Query("""
            select coalesce(sum(t.amount), 0) from Transfer t
            where t.fromAccountId = :accountId and t.createdAt >= :since and t.status <> 'DECLINED'
            """)
    long sumOutgoingSince(Long accountId, Instant since);

    @Query("""
            select coalesce(avg(t.amount), 0) from Transfer t
            where t.fromAccountId = :accountId and t.createdAt >= :since and t.status = 'COMPLETED'
            """)
    double averageCompletedSince(Long accountId, Instant since);

    boolean existsByFromAccountIdAndToAccountIdAndStatus(Long fromAccountId, Long toAccountId, TransferStatus status);

    @Query("select t from Transfer t where t.createdAt >= :since")
    List<Transfer> findCreatedSince(Instant since);
}
