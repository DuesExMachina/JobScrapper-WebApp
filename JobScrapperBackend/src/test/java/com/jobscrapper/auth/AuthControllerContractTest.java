package com.jobscrapper.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import com.jobscrapper.user.User;

class AuthControllerContractTest {

    private AuthService authService;
    private AuthController authController;

    @BeforeEach
    void setUp() {
        authService = org.mockito.Mockito.mock(AuthService.class);
        authController = new AuthController(authService);
        ReflectionTestUtils.setField(authController, "refreshCookieSameSite", "Lax");
    }

    @Test
    void loginReturnsFrontendFieldsAndSetsRefreshCookieWithoutBodyToken() {
        User user = new User();
        user.setEmail("person@example.com");
        user.setName("Person Example");
        user.setRole("ADMIN");
        AuthService.AuthResult result = new AuthService.AuthResult(
                "success", "access-token", "refresh-secret", user, null, null);
        when(authService.loginWithGoogle("google-id-token")).thenReturn(result);

        ResponseEntity<Map<String, Object>> response = authController
                .loginWithGoogle(Map.of("token", "google-id-token"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("success", response.getBody().get("status"));
        assertEquals("access-token", response.getBody().get("jwt"));
        assertEquals(Map.of("email", "person@example.com", "name", "Person Example", "role", "ADMIN"),
                response.getBody().get("user"));
        assertFalse(response.getBody().containsKey("refreshToken"));
        assertTrue(response.getHeaders().getFirst("Set-Cookie").contains("HttpOnly"));
    }

    @Test
    void newUserResponseKeepsExistingShape() {
        when(authService.loginWithGoogle("google-id-token")).thenReturn(
                new AuthService.AuthResult("new_user", null, null, null, "new@example.com", "New User"));

        ResponseEntity<Map<String, Object>> response = authController
                .loginWithGoogle(Map.of("token", "google-id-token"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(Map.of("status", "new_user", "email", "new@example.com", "name", "New User"), response.getBody());
    }

    @Test
    void duplicateRegistrationKeepsConflictContract() {
        when(authService.register("google-id-token", "person@example.com", "Person Example"))
                .thenReturn(new AuthService.AuthResult("already_exists", null, null, null, null, null));

        ResponseEntity<Map<String, Object>> response = authController.register(
                Map.of("token", "google-id-token", "email", "person@example.com", "name", "Person Example"));

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(Map.of("status", "already_exists"), response.getBody());
    }
}