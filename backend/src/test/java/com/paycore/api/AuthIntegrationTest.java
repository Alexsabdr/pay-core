package com.paycore.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paycore.IntegrationTest;
import com.paycore.user.AppUser;
import com.paycore.user.Role;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class AuthIntegrationTest extends IntegrationTest {

    @Test
    void logsInAndReadsProfile() throws Exception {
        AppUser user = user(Role.CLIENT);
        var login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"secret\"}".formatted(user.getUsername())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("CLIENT"))
                .andReturn();
        String token = body(login).get("token").asText();

        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(user.getUsername()));
    }

    @Test
    void wrongPasswordIsUnauthorized() throws Exception {
        AppUser user = user(Role.CLIENT);
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"nope\"}".formatted(user.getUsername())))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ghost\",\"password\":\"nope\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void apiNeedsAToken() throws Exception {
        mvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/accounts").header("Authorization", "Bearer broken.token.value"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customersCannotReachAdminEndpoints() throws Exception {
        mvc.perform(get("/api/admin/reviews").header("Authorization", bearer(user(Role.CLIENT))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/reviews").header("Authorization", bearer(user(Role.ADMIN))))
                .andExpect(status().isOk());
    }
}
