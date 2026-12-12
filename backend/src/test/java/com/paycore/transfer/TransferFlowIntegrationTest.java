package com.paycore.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paycore.IntegrationTest;
import com.paycore.account.Account;
import com.paycore.ledger.ReconciliationService;
import com.paycore.user.AppUser;
import com.paycore.user.Role;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class TransferFlowIntegrationTest extends IntegrationTest {

    @Autowired ReconciliationService reconciliation;

    @Test
    void completesATransferAndKeepsTheLedgerBalanced() throws Exception {
        AppUser anna = user(Role.CLIENT);
        AppUser ivan = user(Role.CLIENT);
        Account from = accountWith(anna, 100_000);
        Account to = accountWith(ivan, 0);

        send(anna, from, to, 25_000, key())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.direction").value("OUT"))
                .andExpect(jsonPath("$.to.name").value(ivan.maskedName()))
                .andExpect(jsonPath("$.riskScore").doesNotExist());

        assertThat(balance(from)).isEqualTo(75_000);
        assertThat(balance(to)).isEqualTo(25_000);
        assertThat(reconciliation.run().consistent()).isTrue();
    }

    @Test
    void aRetryWithTheSameKeyDoesNotMoveMoneyTwice() throws Exception {
        AppUser anna = user(Role.CLIENT);
        Account from = accountWith(anna, 100_000);
        Account to = accountWith(user(Role.CLIENT), 0);
        String key = key();

        String first = send(anna, from, to, 10_000, key)
                .andExpect(header().string("Idempotent-Replayed", "false"))
                .andReturn().getResponse().getContentAsString();
        String second = send(anna, from, to, 10_000, key)
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andReturn().getResponse().getContentAsString();

        assertThat(second).isEqualTo(first);
        assertThat(balance(from)).isEqualTo(90_000);
    }

    @Test
    void theSameKeyWithAnotherBodyIsRejected() throws Exception {
        AppUser anna = user(Role.CLIENT);
        Account from = accountWith(anna, 100_000);
        Account to = accountWith(user(Role.CLIENT), 0);
        String key = key();
        send(anna, from, to, 10_000, key).andExpect(status().isCreated());
        send(anna, from, to, 99_000, key)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("https://paycore.local/problems/idempotency-key-reused"));
    }

    @Test
    void aFailedRequestFreesItsKey() throws Exception {
        AppUser anna = user(Role.CLIENT);
        Account from = accountWith(anna, 5_000);
        Account to = accountWith(user(Role.CLIENT), 0);
        String key = key();

        send(anna, from, to, 10_000, key)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("https://paycore.local/problems/insufficient-funds"));
        deposits.deposit(from.getId(), 10_000, anna.getId(), "Тест");
        send(anna, from, to, 10_000, key).andExpect(status().isCreated());
    }

    @Test
    void cannotSpendSomeoneElsesAccount() throws Exception {
        AppUser anna = user(Role.CLIENT);
        AppUser thief = user(Role.CLIENT);
        Account victim = accountWith(anna, 100_000);
        Account target = accountWith(thief, 0);
        send(thief, victim, target, 10_000, key()).andExpect(status().isNotFound());
        assertThat(balance(victim)).isEqualTo(100_000);
    }

    @Test
    void rejectsInvalidRequests() throws Exception {
        AppUser anna = user(Role.CLIENT);
        Account from = accountWith(anna, 100_000);
        send(anna, from, from, 1_000, key())
                .andExpect(status().isUnprocessableEntity());
        send(anna, from, accountWith(user(Role.CLIENT), 0), -5, key())
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/transfers").header("Authorization", bearer(anna))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(from, from, 1_000)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void largeTransferWaitsForAnalystAndCanBeApproved() throws Exception {
        AppUser anna = user(Role.CLIENT);
        AppUser analyst = user(Role.ADMIN);
        Account from = accountWith(anna, 5_000_000);
        Account to = accountWith(user(Role.CLIENT), 0);

        String id = body(send(anna, from, to, 2_000_000, key())
                        .andExpect(jsonPath("$.status").value("PENDING_REVIEW"))
                        .andReturn()).get("id").asText();
        Account held = accounts.findById(from.getId()).orElseThrow();
        assertThat(held.getBalance()).isEqualTo(5_000_000);
        assertThat(held.available()).isEqualTo(3_000_000);

        mvc.perform(get("/api/admin/reviews").header("Authorization", bearer(analyst)))
                .andExpect(jsonPath("$[?(@.id == '%s')].riskReasons[0]".formatted(id)).exists());
        mvc.perform(post("/api/admin/transfers/{id}/approve", id).header("Authorization", bearer(analyst))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"Клиент подтвердил по телефону\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        assertThat(balance(from)).isEqualTo(3_000_000);
        assertThat(balance(to)).isEqualTo(2_000_000);
        assertThat(accounts.findById(from.getId()).orElseThrow().getReserved()).isZero();

        mvc.perform(post("/api/admin/transfers/{id}/approve", id).header("Authorization", bearer(analyst))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict());
        assertThat(reconciliation.run().consistent()).isTrue();
    }

    @Test
    void declinedReviewReleasesTheReserve() throws Exception {
        AppUser anna = user(Role.CLIENT);
        Account from = accountWith(anna, 5_000_000);
        Account to = accountWith(user(Role.CLIENT), 0);
        String id = body(send(anna, from, to, 2_000_000, key()).andReturn()).get("id").asText();

        mvc.perform(post("/api/admin/transfers/{id}/decline", id).header("Authorization", bearer(user(Role.ADMIN)))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"note\":\"Получатель в стоп-листе\"}"))
                .andExpect(jsonPath("$.status").value("DECLINED"))
                .andExpect(jsonPath("$.decisionNote").value("Получатель в стоп-листе"));

        Account after = accounts.findById(from.getId()).orElseThrow();
        assertThat(after.getBalance()).isEqualTo(5_000_000);
        assertThat(after.available()).isEqualTo(5_000_000);
        assertThat(balance(to)).isZero();
    }

    @Test
    void statementPagesWithACursor() throws Exception {
        AppUser anna = user(Role.CLIENT);
        Account from = accountWith(anna, 100_000);
        Account to = accountWith(user(Role.CLIENT), 0);
        for (int i = 1; i <= 5; i++) send(anna, from, to, i * 100, key()).andExpect(status().isCreated());

        var first = body(mvc.perform(get("/api/accounts/{id}/statement?size=4", from.getId())
                        .header("Authorization", bearer(anna)))
                .andExpect(jsonPath("$.items.length()").value(4))
                .andExpect(jsonPath("$.items[0].amountMinor").value(-500))
                .andReturn());
        long cursor = first.get("nextCursor").asLong();
        mvc.perform(get("/api/accounts/{id}/statement?size=4&before={c}", from.getId(), cursor)
                        .header("Authorization", bearer(anna)))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[1].counterparty").value("Пополнение"))
                .andExpect(jsonPath("$.nextCursor").doesNotExist());
    }

    private ResultActions send(AppUser who, Account from, Account to, long amount, String key) throws Exception {
        return mvc.perform(post("/api/transfers")
                .header("Authorization", bearer(who))
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body(from, to, amount)));
    }

    private static String body(Account from, Account to, long amount) {
        return "{\"fromAccountId\":%d,\"toAccountNumber\":\"%s\",\"amountMinor\":%d,\"description\":\"тест\"}"
                .formatted(from.getId(), to.getNumber(), amount);
    }

    private static String key() {
        return UUID.randomUUID().toString();
    }
}
