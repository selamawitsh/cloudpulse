package com.cloudpulse.auth;

import com.cloudpulse.common.ApiException;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    public record LoginResult(User user, String token) {
    }

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public User register(RegisterRequest request) {
        String email = normalize(request.email());
        if (users.existsByEmail(email)) {
            throw ApiException.conflict("Email is already registered");
        }
        String displayName = request.displayName() == null || request.displayName().isBlank()
                ? null : request.displayName().trim();
        User user = new User(email, passwordEncoder.encode(request.password()), displayName);
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Two requests registered the same email at the same moment; the database unique index caught it.
            throw ApiException.conflict("Email is already registered");
        }
    }

    @Transactional(readOnly = true)
    public LoginResult login(LoginRequest request) {
        // Same message for unknown email and wrong password, so attackers learn nothing.
        User user = users.findByEmail(normalize(request.email()))
                .filter(User::isEnabled)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
        return new LoginResult(user, jwtService.issueToken(user));
    }

    @Transactional(readOnly = true)
    public User getById(UUID id) {
        return users.findById(id).orElseThrow(() -> ApiException.unauthorized("Account no longer exists"));
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
