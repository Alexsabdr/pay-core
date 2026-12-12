package com.paycore.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AccountNumbersTest {

    @Test
    void generatesTwentyDigitRubleAccountsForIndividuals() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1_000; i++) {
            String number = AccountNumbers.next();
            assertThat(AccountNumbers.isWellFormed(number)).isTrue();
            assertThat(number).startsWith("40817810");
            seen.add(number);
        }
        assertThat(seen).hasSize(1_000);
    }

    @Test
    void rejectsMalformedNumbers() {
        assertThat(AccountNumbers.isWellFormed("4081781")).isFalse();
        assertThat(AccountNumbers.isWellFormed("4081781000000000000a")).isFalse();
        assertThat(AccountNumbers.isWellFormed(null)).isFalse();
    }
}
