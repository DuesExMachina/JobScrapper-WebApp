package com.JobScrapper.OrchestratorService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Principal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.JobScrapper.OrchestratorService.models.User;
import com.JobScrapper.OrchestratorService.repositories.UserRepository;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.jackson2.JacksonFactory;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@RestController
@RequestMapping("/api/orchestrator/")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true")
class OrchestratorServiceController {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Duration ACCESS_TOKEN_LIFETIME = Duration.ofMinutes(15);
    private static final Duration REFRESH_TOKEN_LIFETIME = Duration.ofDays(7);

    // Token Id for our app, we will use this to verify the token sent by the
    // frontend
    @Value("${google.oauth.client-id}")
    private String CLIENT_ID; // We
                              // need
                              // to
                              // generate
                              // this
                              // later
                              // from
                              // google
                              // cloud
    @Value("${google.jwt.secret}")
    private String JWT_SECRET; // In prod we will be storing fetching it from vault using
                               // enviroment spec ific secret
    @Value("${google.oauth.client-secret}")
    private String CLIENT_SECRET; // We need to generate this later
                                  // from google cloud console

    @Autowired
    private UserRepository userRepository;

    @Value("${app.resume.storage-dir:./uploads/resumes}")
    private String resumeStorageDirectory;

    @Value("${app.auth.cookie-secure:false}")
    private boolean refreshCookieSecure;

    @Value("${app.auth.cookie-same-site:Lax}")
    private String refreshCookieSameSite;

    @GetMapping("/resume")
    public ResponseEntity<Map<String, Object>> getResume(Principal principal) {
        // The JWT filter supplies the authenticated email; the client does not choose
        // the account.
        User user = findAuthenticatedUser(principal); // query the DB for the user based on the email from the JWT token
        Map<String, Object> response = new HashMap<>();
        response.put("uploaded", user.getResumeStorageKey() != null);
        response.put("fileName", user.getResumeFileName());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/resume")
    public ResponseEntity<Map<String, Object>> uploadResume(
            @RequestParam("file") MultipartFile file,
            Principal principal) {
        Map<String, Object> response = new HashMap<>();
        String originalFileName = file.getOriginalFilename();
        String extension = originalFileName == null
                ? ""
                : originalFileName.substring(originalFileName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);

        if (file.isEmpty() || !(extension.equals("pdf") || extension.equals("docx"))) {
            response.put("message", "Choose a non-empty PDF or DOCX file.");
            return ResponseEntity.badRequest().body(response);
        }

        try {
            User user = findAuthenticatedUser(principal);
            // Keep the uploaded file under a generated name; retain the original name only
            // for display.
            String storageKey = UUID.randomUUID() + "." + extension;
            Path storageDirectory = Paths.get(resumeStorageDirectory).toAbsolutePath().normalize();
            Files.createDirectories(storageDirectory);
            Path destination = storageDirectory.resolve(storageKey);
            try (var inputStream = file.getInputStream()) {
                Files.copy(inputStream, destination, StandardCopyOption.REPLACE_EXISTING);
            }

            String previousStorageKey = user.getResumeStorageKey();
            user.setResumeStorageKey(storageKey);
            user.setResumeFileName(Paths.get(originalFileName).getFileName().toString());
            userRepository.save(user);

            // Once the replacement is stored and linked, the previous copy is no longer
            // needed.
            if (previousStorageKey != null && !previousStorageKey.equals(storageKey)) {
                Files.deleteIfExists(storageDirectory.resolve(previousStorageKey).normalize());
            }

            response.put("status", "uploaded");
            response.put("fileName", user.getResumeFileName());
            return ResponseEntity.ok(response);
        } catch (IOException e) {
            response.put("message", "The resume could not be stored.");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        } catch (AccessDeniedException e) {
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
        }
    }

    private User findAuthenticatedUser(Principal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication is required.");
        }
        return userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new AccessDeniedException("Authenticated user was not found."));
    }

    // Define your REST endpoints here and use orchestratorService to handle the
    // logic
    @GetMapping("/health")
    public Map<String, Object> healthCheck() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "Orchestrator is running");
        response.put("timestamp", LocalDateTime.now().toString());
        response.put("version", "v1");
        return response;
    }

    @PostMapping("/test-scrape")
    public Map<String, Object> testScrape(@RequestBody Map<String, String> request) {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "Orchestrator is running");
        response.put("timestamp", LocalDateTime.now().toString());
        response.put("version", "v1");
        return response;
    }

    @PostMapping("dummyAuth/google")
    public Map<String, Object> dummyGoogleAuth(@RequestBody Map<String, String> request) {

        String token = request.get("token");

        // For now mock verification, later we can verify with Google API'
        Map<String, Object> user = new HashMap<>();
        user.put("name", "Test User");
        user.put("email", "testuser@example.com");

        Map<String, Object> response = new HashMap<>();
        response.put("message", "Login successful");
        response.put("jwt", "mock-jwt-token"); // Replace with actual JWT generation logic
        response.put("user", user);

        return response;

    }

    @PostMapping("Auth/google")
    public ResponseEntity<Map<String, Object>> googleAuth(@RequestBody Map<String, String> request) {

        Map<String, Object> response = new HashMap<>();

        try {
            String token = request.get("token"); // exctract the token from the request body

            // Check is token is valid or not
            if (token == null || token.isBlank()) {
                response.put("status", "error");
                response.put("message", "Token is missing");
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response); // Bad request = 400
            }

            // Create the token verifier
            GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(
                    new NetHttpTransport(),
                    JacksonFactory.getDefaultInstance())
                    .setAudience(Collections.singletonList(CLIENT_ID))
                    .build();

            // Verify the sent token against the client id of the app
            GoogleIdToken idToken = verifier.verify(token);

            if (idToken != null) {
                // get user details from verified token
                GoogleIdToken.Payload payload = idToken.getPayload();

                String email = payload.getEmail();
                String name = (String) payload.get("name");

                // Check in DB if user exists, if not create a new user and then generate JWT
                // for the user
                Optional<User> userOpt = userRepository.findByEmail(email);

                if (userOpt.isPresent()) {
                    response.put("status", "success");
                    User user = userOpt.get();
                    user.setName(name);
                    return authenticationResponse(user, "success", HttpStatus.OK);
                }
                // else
                response.put("status", "new_user");
                response.put("email", email);
                response.put("name", name);
                return ResponseEntity.ok(response);

            }

            // else idToken received is null
            response.put("status", "error");
            response.put("message", "Invalid ID token");
            return ResponseEntity.status(400).body(response);

        } catch (Exception e) { // token is invalid
            e.printStackTrace();
            response.put("status", "error");
            response.put("message", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }
        // return response;

    }

    @PostMapping("/auth/register")
    public ResponseEntity<Map<String, Object>> registerUser(@RequestBody Map<String, String> request) {

        String email = request.get("email");
        String name = request.get("name");

        Map<String, Object> response = new HashMap<>();

        if (email == null || email.isBlank() || name == null || name.isBlank()) {
            response.put("status", "error");
            response.put("message", "Email and name are required");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
        }

        if (userRepository.findByEmail(email).isPresent()) {
            response.put("status", "already_exists");
            return ResponseEntity.status(HttpStatus.CONFLICT).body(response); // Conflict = 409
        }

        User user = new User();
        user.setEmail(email);
        user.setName(name);
        user.setRole("USER");

        userRepository.save(user);

        return authenticationResponse(user, "registered", HttpStatus.CREATED);
    }

    @PostMapping("/auth/refresh")
    public ResponseEntity<Map<String, Object>> refreshToken(
            @CookieValue(name = "refreshToken", required = false) String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return authenticationError("Refresh token is missing or expired.");
        }

        Optional<User> userOpt = userRepository.findByRefreshToken(hashRefreshToken(refreshToken));
        if (userOpt.isEmpty()) {
            return authenticationError("Refresh token is invalid or expired.");
        }

        User user = userOpt.get();
        if (user.getRefreshTokenExpiry() == null || !user.getRefreshTokenExpiry().isAfter(LocalDateTime.now())) {
            user.setRefreshToken(null);
            user.setRefreshTokenExpiry(null);
            userRepository.save(user);
            return authenticationError("Refresh token is invalid or expired.");
        }

        return authenticationResponse(user, "success", HttpStatus.OK);
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Map<String, Object>> logout(
            @CookieValue(name = "refreshToken", required = false) String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            userRepository.findByRefreshToken(hashRefreshToken(refreshToken)).ifPresent(user -> {
                user.setRefreshToken(null);
                user.setRefreshTokenExpiry(null);
                userRepository.save(user);
            });
        }

        Map<String, Object> response = new HashMap<>();
        response.put("status", "logged_out");
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, expiredRefreshCookie().toString())
                .body(response);
    }

    private ResponseEntity<Map<String, Object>> authenticationResponse(
            User user,
            String status,
            HttpStatus httpStatus) {
        String refreshToken = createRefreshToken();
        user.setRefreshToken(hashRefreshToken(refreshToken));
        user.setRefreshTokenExpiry(LocalDateTime.now().plus(REFRESH_TOKEN_LIFETIME));
        userRepository.save(user);

        Map<String, Object> userData = new HashMap<>();
        userData.put("email", user.getEmail());
        userData.put("name", user.getName());
        userData.put("role", user.getRole());

        Map<String, Object> response = new HashMap<>();
        response.put("status", status);
        response.put("jwt", createAccessToken(user));
        response.put("user", userData);

        return ResponseEntity.status(httpStatus)
                .header(HttpHeaders.SET_COOKIE, refreshCookie(refreshToken).toString())
                .body(response);
    }

    private ResponseEntity<Map<String, Object>> authenticationError(String message) {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "error");
        response.put("message", message);
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.SET_COOKIE, expiredRefreshCookie().toString())
                .body(response);
    }

    private String createAccessToken(User user) {
        SecretKey key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(user.getEmail())
                .claim("name", user.getName())
                .issuedAt(new Date(now))
                .expiration(new Date(now + ACCESS_TOKEN_LIFETIME.toMillis()))
                .signWith(key)
                .compact();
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
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable.", e);
        }
    }

    private ResponseCookie refreshCookie(String refreshToken) {
        return ResponseCookie.from("refreshToken", refreshToken)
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

/*
 * Flow:
 * 1. Front end sends the auth token as part of request body
 * 2. We extract the token from requestbody
 * 3. Create the google token verifier
 * 4. Verify the token against our client id
 * 5. If token is valid then we extract user details from the token
 * Check in DB if user exists with the email from the token payload
 * 6. Generate the jwt token
 * 7. Put the user details and jwt token in response and send it back to
 * frontend
 * 8. Else if token is not valid then put the error message in the response
 * 9. Send the response back to frontend
 */