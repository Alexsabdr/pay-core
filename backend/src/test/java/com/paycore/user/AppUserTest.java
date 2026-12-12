package com.paycore.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class AppUserTest {

    @Test
    void masksTheSurname() {
        assertThat(user("Иван Петров").maskedName()).isEqualTo("Иван П.");
        assertThat(user("  Анна   Смирнова ").maskedName()).isEqualTo("Анна С.");
        assertThat(user("Мадонна").maskedName()).isEqualTo("Мадонна");
    }

    private static AppUser user(String name) {
        return new AppUser("u", "hash", name, Role.CLIENT, Instant.EPOCH);
    }
}
