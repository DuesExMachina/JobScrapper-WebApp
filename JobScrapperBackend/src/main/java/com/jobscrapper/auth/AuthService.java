package com.jobscrapper.auth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Collections;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.jobscrapper.user.User;
import com.jobscrapper.user.UserService;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.jackson2.JacksonFactory;

@Service
@Transactional
public class AuthService {

	private static final SecureRandom SECURE_RANDOM = new SecureRandom();
	private static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(7);

	private final UserService userService;
	private final JwtService jwtService;

	@Value("${google.oauth.client-id}")
	private String googleClientId;

	public AuthService(UserService userService, JwtService jwtService) {
		this.userService = userService;
		this.jwtService = jwtService;
	}

	public AuthResult loginWithGoogle(String googleIdToken) {
		if (googleIdToken == null || googleIdToken.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token is missing");
		}

		try {
			GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(
					new NetHttpTransport(), JacksonFactory.getDefaultInstance())
					.setAudience(Collections.singletonList(googleClientId))
					.build();
			GoogleIdToken verifiedToken = verifier.verify(googleIdToken);
			if (verifiedToken == null) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Google ID token is invalid.");
			}

			GoogleIdToken.Payload payload = verifiedToken.getPayload();
			String email = payload.getEmail();
			String name = (String) payload.get("name");
			if (email == null || name == null) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Google account details are incomplete.");
			}

			Optional<User> user = userService.findByEmail(email);
			if (user.isEmpty()) {
				return new AuthResult("new_user", null, null, null, email, name);
			}

			User existingUser = user.get();
			existingUser.setName(name);
			return createSession(existingUser, "success");
		} catch (GeneralSecurityException | IOException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Google ID token could not be verified.", exception);
		}
	}

	public AuthResult register(String email, String name) {
		if (email == null || email.isBlank() || name == null || name.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email and name are required.");
		}
		if (userService.findByEmail(email).isPresent()) {
			return new AuthResult("already_exists", null, null, null, null, null);
		}

		User user = new User();
		user.setEmail(email);
		user.setName(name);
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