package com.pulsewatch.service;

import com.pulsewatch.dto.AuthRequest;
import com.pulsewatch.dto.AuthResponse;
import com.pulsewatch.dto.RegisterRequest;
import com.pulsewatch.model.UserAccount;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {
    private final Map<String, UserAccount> usersByEmail = new ConcurrentHashMap<>();
    private final Map<String, UUID> sessions = new ConcurrentHashMap<>();

    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (usersByEmail.containsKey(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account already exists for this email.");
        }
        UserAccount user = new UserAccount(UUID.randomUUID(), request.fullName().trim(), email,
                hashPassword(request.password()), Instant.now());
        usersByEmail.put(email, user);
        return createSession(user);
    }

    public AuthResponse login(AuthRequest request) {
        UserAccount user = usersByEmail.get(normalizeEmail(request.email()));
        if (user == null || !user.passwordHash().equals(hashPassword(request.password()))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }
        return createSession(user);
    }

    public boolean isValidToken(String token) {
        return token != null && sessions.containsKey(token);
    }

    private AuthResponse createSession(UserAccount user) {
        String token = "pw_" + UUID.randomUUID().toString().replace("-", "");
        sessions.put(token, user.id());
        return new AuthResponse(token, user.id(), user.fullName(), user.email());
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String hashPassword(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(password.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hashed);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
