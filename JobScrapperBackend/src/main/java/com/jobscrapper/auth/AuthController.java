package com.jobscrapper.auth;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.jobscrapper.user.User;

@RestController
@RequestMapping("/api/orchestrator")
public class AuthController {

    private static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(7);

    private final AuthService authService;

    @Value("${app.auth.cookie-secure:false}")
    private boolean refreshCookieSecure;

    @Value("${app.auth.cookie-same-site:Lax}")
    private String refreshCookieSameSite;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/Auth/google")
    public ResponseEntity<Map<String, Object>> loginWithGoogle(@RequestBody Map<String, String> request) {
        AuthService.AuthResult result = authService.loginWithGoogle(request.get("token"));
        if ("new_user".equals(result.status())) {
            Map<String, Object> response = new HashMap<>();
            response.put("status", result.status());
            response.put("email", result.email());
            response.put("name", result.name());
            return ResponseEntity.ok(response);
        }
        return sessionResponse(result, HttpStatus.OK);
    }

    @PostMapping("/auth/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody Map<String, String> request) {
        AuthService.AuthResult result = authService.register(
                request.get("token"), request.get("email"), request.get("name"));
        if ("already_exists".equals(result.status())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("status", "already_exists"));
        }
        return sessionResponse(result, HttpStatus.CREATED);
    }

    @PostMapping("/auth/refresh")
    public ResponseEntity<Map<String, Object>> refresh(
            @CookieValue(name = "refreshToken", required = false) String refreshToken) {
        try {
            return sessionResponse(authService.refresh(refreshToken), HttpStatus.OK);
        } catch (ResponseStatusException exception) {
            if (exception.getStatusCode() != HttpStatus.UNAUTHORIZED) {
                throw exception;
            }
            Map<String, Object> response = new HashMap<>();
            response.put("status", "error");
            response.put("message", exception.getReason());
            return ResponseEntity.status(exception.getStatusCode())
                    .header(HttpHeaders.SET_COOKIE, expiredRefreshCookie().toString())
                    .body(response);
        }
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Map<String, Object>> logout(
            @CookieValue(name = "refreshToken", required = false) String refreshToken) {
        authService.logout(refreshToken);
        Map<String, Object> response = Map.of("status", "logged_out");
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, expiredRefreshCookie().toString())
                .body(response);
    }

    private ResponseEntity<Map<String, Object>> sessionResponse(AuthService.AuthResult result, HttpStatus status) {
        Map<String, Object> user = userResponse(result.user());
        Map<String, Object> response = new HashMap<>();
        response.put("status", result.status());
        response.put("jwt", result.jwt());
        response.put("user", user);
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, refreshCookie(result.refreshToken()).toString())
                .body(response);
    }

    private Map<String, Object> userResponse(User user) {
        Map<String, Object> response = new HashMap<>();
        response.put("email", user.getEmail());
        response.put("name", user.getName());
        response.put("role", user.getRole());
        return response;
    }

    private ResponseCookie refreshCookie(String token) {
        return ResponseCookie.from("refreshToken", token)
                .httpOnly(true)
                .secure(refreshCookieSecure)
                .sameSite(refreshCookieSameSite)
                .path("/api/orchestrator/auth")
                .maxAge(REFRESH_TOKEN_LIFETIME)
                .build();
    }

    private ResponseCookie expiredRefreshCookie() {
        return ResponseCookie.from("refreshToken", "")
                .httpOnly(true)
                .secure(refreshCookieSecure)
                .sameSite(refreshCookieSameSite)
                .path("/api/orchestrator/auth")
                .maxAge(Duration.ZERO)
                .build();
    }
}