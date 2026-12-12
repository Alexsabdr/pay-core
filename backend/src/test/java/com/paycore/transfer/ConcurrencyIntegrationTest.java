package com.paycore.transfer;

import static org.assertj.core.api.Assertions.assertThat;

import com.paycore.IntegrationTest;
import com.paycore.account.Account;
import com.paycore.account.InsufficientFundsException;
import com.paycore.ledger.ReconciliationService;
import com.paycore.user.AppUser;
import com.paycore.user.Role;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Real threads against the real database: the cases that unit tests cannot show. */
class ConcurrencyIntegrationTest extends IntegrationTest {

    @Autowired TransferService transfers;
    @Autowired ReconciliationService reconciliation;

    @Test
    void parallelTransfersNeverOverdraw() throws Exception {
        AppUser anna = user(Role.CLIENT);
        Account from = accountWith(anna, 10_000);
        Account to = accountWith(user(Role.CLIENT), 0);

        List<Boolean> results = runConcurrently(20, i ->
                transfers.transfer(anna.getId(), new TransferCommand(from.getId(), to.getNumber(), 1_000, null)));

        assertThat(results.stream().filter(ok -> ok).count()).isEqualTo(10);
        assertThat(balance(from)).isZero();
        assertThat(balance(to)).isEqualTo(10_000);
        assertThat(reconciliation.run().consistent()).isTrue();
    }

    @Test
    void oppositeTransfersDoNotDeadlock() throws Exception {
        AppUser anna = user(Role.CLIENT);
        AppUser ivan = user(Role.CLIENT);
        Account a = accountWith(anna, 100_000);
        Account b = accountWith(ivan, 100_000);

        List<Boolean> results = runConcurrently(40, i -> i % 2 == 0
                ? transfers.transfer(anna.getId(), new TransferCommand(a.getId(), b.getNumber(), 500, null))
                : transfers.transfer(ivan.getId(), new TransferCommand(b.getId(), a.getNumber(), 500, null)));

        assertThat(results).containsOnly(true);
        assertThat(balance(a) + balance(b)).isEqualTo(200_000);
        assertThat(balance(a)).isEqualTo(100_000);
    }

    interface Job {
        Transfer run(int i);
    }

    /** Starts all jobs at once; true = completed, false = rejected for lack of money. */
    private static List<Boolean> runConcurrently(int count, Job job) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int n = i;
            futures.add(pool.submit(() -> {
                start.await();
                try {
                    return job.run(n).getStatus() == TransferStatus.COMPLETED;
                } catch (InsufficientFundsException e) {
                    return false;
                }
            }));
        }
        start.countDown();
        List<Boolean> results = new ArrayList<>();
        for (Future<Boolean> f : futures) results.add(f.get(30, TimeUnit.SECONDS));
        pool.shutdown();
        return results;
    }
}
