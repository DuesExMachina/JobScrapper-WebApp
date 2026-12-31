package com.jobscrapper.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.jobscrapper.user.User;
import com.jobscrapper.user.UserService;

@Service
@Transactional
public class AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(7);

    private final UserService userService;
    private final JwtService jwtService;
    private final GoogleIdentityVerifier googleIdentityVerifier;

    public AuthService(
            UserService userService,
            JwtService jwtService,
            GoogleIdentityVerifier googleIdentityVerifier) {
        this.userService = userService;
        this.jwtService = jwtService;
        this.googleIdentityVerifier = googleIdentityVerifier;
    }

    public AuthResult loginWithGoogle(String googleIdToken) {
        GoogleIdentityVerifier.VerifiedGoogleIdentity identity = googleIdentityVerifier.verify(googleIdToken);
        Optional<User> user = userService.findByEmail(identity.email());
        if (user.isEmpty()) {
            return new AuthResult("new_user", null, null, null, identity.email(), identity.name());
        }

        User existingUser = user.get();
        existingUser.setName(identity.name());
        return createSession(existingUser, "success");
    }

    public AuthResult register(String googleIdToken, String email, String name) {
        if (email == null || email.isBlank() || name == null || name.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email and name are required.");
        }

        GoogleIdentityVerifier.VerifiedGoogleIdentity identity = googleIdentityVerifier.verify(googleIdToken);
        if (!identity.email().equalsIgnoreCase(email.trim())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Registration email must match the verified Google account.");
        }
        if (userService.findByEmail(identity.email()).isPresent()) {
            return new AuthResult("already_exists", null, null, null, null, null);
        }

        User user = new User();
        user.setEmail(identity.email());
        user.setName(identity.name());
        user.setRole("USER");
        return createSession(user, "registered");
    }

    public AuthResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is missing or expired.");
        }

        Optional<User> user = userService.findByRefreshToken(hashRefreshToken(rawRefreshToken));
        if (user.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired.");
        }

        User authenticatedUser = user.get();
        if (authenticatedUser.getRefreshTokenExpiry() == null
                || !authenticatedUser.getRefreshTokenExpiry().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired.");
        }
        return createSession(authenticatedUser, "success");
    }

    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        userService.findByRefreshToken(hashRefreshToken(rawRefreshToken)).ifPresent(user -> {
            user.setRefreshToken(null);
            user.setRefreshTokenExpiry(null);
            userService.save(user);
        });
    }

    private AuthResult createSession(User user, String status) {
        String refreshToken = createRefreshToken();
        user.setRefreshToken(hashRefreshToken(refreshToken));
        user.setRefreshTokenExpiry(LocalDateTime.now().plus(REFRESH_TOKEN_LIFETIME));
        User savedUser = userService.save(user);
        return new AuthResult(status, jwtService.createAccessToken(savedUser), refreshToken, savedUser, null, null);
    }

    private String createRefreshToken() {
        byte[] tokenBytes = new byte[32];
        SECURE_RANDOM.nextBytes(tokenBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
    }

    private String hashRefreshToken(String refreshToken) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(refreshToken.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    public record AuthResult(String status, String jwt, String refreshToken, User user, String email, String name) {
    }
}