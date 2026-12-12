package com.paycore.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class AccountTest {

    private final Account account = new Account("40817810000000000001", 1L, "Основной", "RUB", Instant.EPOCH);

    @Test
    void creditAndDebitChangeTheBalance() {
        account.credit(10_000);
        account.debit(2_500);
        assertThat(account.getBalance()).isEqualTo(7_500);
    }

    @Test
    void customerAccountNeverGoesNegative() {
        account.credit(1_000);
        assertThatThrownBy(() -> account.debit(1_001)).isInstanceOf(InsufficientFundsException.class);
        assertThat(account.getBalance()).isEqualTo(1_000);
    }

    @Test
    void reservedMoneyIsNotAvailableButStaysOnBalance() {
        account.credit(10_000);
        account.reserve(7_000);
        assertThat(account.getBalance()).isEqualTo(10_000);
        assertThat(account.available()).isEqualTo(3_000);
        assertThatThrownBy(() -> account.debit(5_000)).isInstanceOf(InsufficientFundsException.class);
    }

    @Test
    void debitReservedSpendsTheHold() {
        account.credit(10_000);
        account.reserve(7_000);
        account.debitReserved(7_000);
        assertThat(account.getBalance()).isEqualTo(3_000);
        assertThat(account.getReserved()).isZero();
    }

    @Test
    void releaseReturnsTheHold() {
        account.credit(10_000);
        account.reserve(7_000);
        account.release(7_000);
        assertThat(account.available()).isEqualTo(10_000);
    }

    @Test
    void rejectsNonPositiveAmounts() {
        assertThatThrownBy(() -> account.credit(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> account.debit(-5)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void blockedAccountFailsTheCheck() {
        account.block();
        assertThatThrownBy(account::ensureActive).isInstanceOf(AccountBlockedException.class);
    }
}
