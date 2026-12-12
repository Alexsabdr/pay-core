package com.paycore.api;

import com.paycore.security.AuthService;
import com.paycore.security.CurrentUser;
import com.paycore.security.TokenService;
import com.paycore.user.AppUser;
import com.paycore.user.Role;
import com.paycore.user.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AuthController {

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {}

    public record Me(long id, String username, String fullName, Role role) {
        static Me of(AppUser u) {
            return new Me(u.getId(), u.getUsername(), u.getFullName(), u.getRole());
        }
    }

    public record LoginResponse(String token, Instant expiresAt, Me user) {}

    private final AuthService auth;
    private final UserRepository users;

    public AuthController(AuthService auth, UserRepository users) {
        this.auth = auth;
        this.users = users;
    }

    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        TokenService.IssuedToken token = auth.login(request.username(), request.password());
        AppUser user = users.findByUsername(request.username().trim().toLowerCase()).orElseThrow();
        return new LoginResponse(token.token(), token.expiresAt(), Me.of(user));
    }

    @GetMapping("/me")
    public Me me(@AuthenticationPrincipal Jwt jwt) {
        return Me.of(users.findById(CurrentUser.id(jwt)).orElseThrow());
    }
}
