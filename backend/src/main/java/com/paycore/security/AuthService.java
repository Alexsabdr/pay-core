package com.paycore.security;

import com.paycore.user.AppUser;
import com.paycore.user.UserRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    /** Compared against when the user does not exist, so both cases take the same time. */
    private final String dummyHash;

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final TokenService tokens;

    public AuthService(UserRepository users, PasswordEncoder passwords, TokenService tokens) {
        this.users = users;
        this.passwords = passwords;
        this.tokens = tokens;
        this.dummyHash = passwords.encode("timing-equaliser");
    }

    @Transactional(readOnly = true)
    public TokenService.IssuedToken login(String username, String password) {
        AppUser user = users.findByUsername(username.trim().toLowerCase()).orElse(null);
        boolean matches = passwords.matches(password, user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !matches) throw new BadCredentialsException("Неверный логин или пароль");
        return tokens.issue(user);
    }
}
