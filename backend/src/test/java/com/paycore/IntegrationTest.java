package com.paycore;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paycore.account.Account;
import com.paycore.account.AccountRepository;
import com.paycore.account.AccountService;
import com.paycore.security.TokenService;
import com.paycore.transfer.DepositService;
import com.paycore.user.AppUser;
import com.paycore.user.Role;
import com.paycore.user.UserRepository;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** One Spring context for all integration tests; each test creates its own users so they do not interfere. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTest {

    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected UserRepository users;
    @Autowired protected AccountRepository accounts;
    @Autowired protected AccountService accountService;
    @Autowired protected DepositService deposits;
    @Autowired protected TokenService tokens;
    @Autowired protected PasswordEncoder passwords;

    protected AppUser user(Role role) {
        int n = SEQ.incrementAndGet();
        return users.save(new AppUser("user" + n + "-" + UUID.randomUUID().toString().substring(0, 6),
                passwords.encode("secret"), "Тест Тестов" + n, role, Instant.now()));
    }

    protected Account accountWith(AppUser owner, long balance) {
        Account account = accountService.open(owner.getId(), "Тестовый");
        if (balance > 0) deposits.deposit(account.getId(), balance, owner.getId(), "Тест");
        return accounts.findById(account.getId()).orElseThrow();
    }

    protected long balance(Account account) {
        return accounts.findById(account.getId()).orElseThrow().getBalance();
    }

    protected String bearer(AppUser user) {
        return "Bearer " + tokens.issue(user).token();
    }

    protected JsonNode body(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsString());
    }
}
