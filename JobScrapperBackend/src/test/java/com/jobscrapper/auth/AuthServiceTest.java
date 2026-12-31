package com.jobscrapper.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.jobscrapper.user.User;
import com.jobscrapper.user.UserService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserService userService;

    @Mock
    private JwtService jwtService;

    @Mock
    private GoogleIdentityVerifier googleIdentityVerifier;

    @InjectMocks
    private AuthService authService;

    @BeforeEach
    void saveReturnsArgument() {
        lenient().when(userService.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void registrationCreatesUserRoleAndHashedRefreshToken() {
        when(userService.findByEmail("person@example.com")).thenReturn(Optional.empty());
        when(jwtService.createAccessToken(any(User.class))).thenReturn("access-token");
        when(googleIdentityVerifier.verify("verified-google-token"))
                .thenReturn(new GoogleIdentityVerifier.VerifiedGoogleIdentity("person@example.com", "Verified Name"));

        AuthService.AuthResult result = authService.register(
                "verified-google-token", "person@example.com", "Untrusted Request Name");

        assertEquals("registered", result.status());
        assertEquals("USER", result.user().getRole());
        assertEquals("Verified Name", result.user().getName());
        assertEquals("access-token", result.jwt());
        assertNotNull(result.refreshToken());
        assertNotEquals(result.refreshToken(), result.user().getRefreshToken());
        assertEquals(hash(result.refreshToken()), result.user().getRefreshToken());
        assertNotNull(result.user().getRefreshTokenExpiry());
    }

    @Test
    void registrationRejectsEmailDifferentFromVerifiedGoogleAccount() {
        when(googleIdentityVerifier.verify("verified-google-token"))
                .thenReturn(new GoogleIdentityVerifier.VerifiedGoogleIdentity("owner@example.com", "Owner"));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.register("verified-google-token", "victim@example.com", "Victim"));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(userService, never()).save(any(User.class));
    }

    @Test
    void refreshRotatesTokenAndPreservesExistingRole() {
        String oldToken = "old-refresh-token";
        User user = new User();
        user.setEmail("person@example.com");
        user.setName("Person Example");
        user.setRole("ADMIN");
        user.setRefreshToken(hash(oldToken));
        user.setRefreshTokenExpiry(LocalDateTime.now().plusDays(1));
        when(userService.findByRefreshToken(hash(oldToken))).thenReturn(Optional.of(user));
        when(jwtService.createAccessToken(user)).thenReturn("new-access-token");

        AuthService.AuthResult result = authService.refresh(oldToken);

        assertEquals("success", result.status());
        assertEquals("ADMIN", result.user().getRole());
        assertEquals("new-access-token", result.jwt());
        assertNotEquals(oldToken, result.refreshToken());
        assertEquals(hash(result.refreshToken()), user.getRefreshToken());
        assertNotEquals(hash(oldToken), user.getRefreshToken());
        assertTrueFutureExpiry(user.getRefreshTokenExpiry());
    }

    @Test
    void expiredRefreshTokenIsRejectedWithoutIssuingTokens() {
        String token = "expired-refresh-token";
        User user = new User();
        user.setRefreshToken(hash(token));
        user.setRefreshTokenExpiry(LocalDateTime.now().minusMinutes(1));
        when(userService.findByRefreshToken(hash(token))).thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.refresh(token));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(jwtService, never()).createAccessToken(any(User.class));
    }

    @Test
    void logoutRevokesStoredRefreshTokenHash() {
        String token = "refresh-token";
        User user = new User();
        user.setRefreshToken(hash(token));
        user.setRefreshTokenExpiry(LocalDateTime.now().plusDays(1));
        when(userService.findByRefreshToken(hash(token))).thenReturn(Optional.of(user));

        authService.logout(token);

        assertEquals(null, user.getRefreshToken());
        assertEquals(null, user.getRefreshTokenExpiry());
        verify(userService).save(user);
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception exception) {
            throw new AssertionError(exception);
        }
    }

    private void assertTrueFutureExpiry(LocalDateTime expiry) {
        org.junit.jupiter.api.Assertions.assertTrue(expiry.isAfter(LocalDateTime.now()));
    }
}