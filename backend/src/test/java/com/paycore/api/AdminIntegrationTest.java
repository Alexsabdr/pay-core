package com.paycore.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paycore.IntegrationTest;
import com.paycore.account.Account;
import com.paycore.user.AppUser;
import com.paycore.user.Role;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class AdminIntegrationTest extends IntegrationTest {

    @Test
    void depositsThroughTheApiAndReconciles() throws Exception {
        AppUser analyst = user(Role.ADMIN);
        Account account = accountWith(user(Role.CLIENT), 0);

        mvc.perform(post("/api/admin/accounts/{id}/deposit", account.getId()).header("Authorization", bearer(analyst))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amountMinor\":123456}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("DEPOSIT"));

        mvc.perform(get("/api/admin/reconciliation").header("Authorization", bearer(analyst)))
                .andExpect(jsonPath("$.ledgerTotal").value(0))
                .andExpect(jsonPath("$.consistent").value(true))
                .andExpect(jsonPath("$.mismatches").isEmpty());
    }

    @Test
    void blockedAccountCannotSendOrReceive() throws Exception {
        AppUser analyst = user(Role.ADMIN);
        AppUser anna = user(Role.CLIENT);
        Account from = accountWith(anna, 10_000);
        Account to = accountWith(user(Role.CLIENT), 0);

        mvc.perform(patch("/api/admin/accounts/{id}", to.getId()).header("Authorization", bearer(analyst))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"blocked\":true}"))
                .andExpect(jsonPath("$.status").value("BLOCKED"));

        mvc.perform(post("/api/transfers").header("Authorization", bearer(anna))
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fromAccountId\":%d,\"toAccountNumber\":\"%s\",\"amountMinor\":100}"
                                .formatted(from.getId(), to.getNumber())))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("https://paycore.local/problems/account-blocked"));
    }

    @Test
    void statsCoverTwoWeeks() throws Exception {
        mvc.perform(get("/api/admin/stats").header("Authorization", bearer(user(Role.ADMIN))))
                .andExpect(jsonPath("$.days.length()").value(14))
                .andExpect(jsonPath("$.byStatus.COMPLETED").isNumber());
    }

    @Test
    void lookupShowsOnlyAMaskedName() throws Exception {
        AppUser ivan = user(Role.CLIENT);
        Account account = accountWith(ivan, 0);
        mvc.perform(get("/api/accounts/lookup?number={n}", account.getNumber()).header("Authorization", bearer(user(Role.CLIENT))))
                .andExpect(jsonPath("$.name").value(ivan.maskedName()));
        mvc.perform(get("/api/accounts/lookup?number=30102810000000000001").header("Authorization", bearer(user(Role.CLIENT))))
                .andExpect(status().isNotFound());
    }
}
