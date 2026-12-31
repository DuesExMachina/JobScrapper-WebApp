package com.jobscrapper.auth;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Collections;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.jackson2.JacksonFactory;

@Service
public class GoogleIdentityVerifier {

    @Value("${google.oauth.client-id}")
    private String googleClientId;

    public VerifiedGoogleIdentity verify(String idToken) {
        if (idToken == null || idToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token is missing");
        }

        try {
            GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(
                    new NetHttpTransport(), JacksonFactory.getDefaultInstance())
                    .setAudience(Collections.singletonList(googleClientId))
                    .build();
            GoogleIdToken verifiedToken = verifier.verify(idToken);
            if (verifiedToken == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Google ID token is invalid.");
            }

            GoogleIdToken.Payload payload = verifiedToken.getPayload();
            String email = payload.getEmail();
            String name = (String) payload.get("name");
            if (!Boolean.TRUE.equals(payload.getEmailVerified()) || email == null || email.isBlank()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "A verified Google email is required.");
            }
            if (name == null || name.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Google account name is missing.");
            }
            return new VerifiedGoogleIdentity(email, name);
        } catch (GeneralSecurityException | IOException | IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Google ID token could not be verified.",
                    exception);
        }
    }

    public record VerifiedGoogleIdentity(String email, String name) {
    }
}