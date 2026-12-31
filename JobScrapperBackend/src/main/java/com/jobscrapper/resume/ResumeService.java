package com.jobscrapper.resume;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.jobscrapper.user.User;
import com.jobscrapper.user.UserService;

@Service
public class ResumeService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ResumeService.class);

    private final UserService userService;
    private final ResumeFileValidator fileValidator;
    private final ResumeParser resumeParser;
    private final Path storageDirectory;

    public ResumeService(
            UserService userService,
            ResumeFileValidator fileValidator,
            ResumeParser resumeParser,
            @Value("${app.resume.storage-dir:./private-resumes}") String storageDirectory) {
        this.userService = userService;
        this.fileValidator = fileValidator;
        this.resumeParser = resumeParser;
        this.storageDirectory = Paths.get(storageDirectory).toAbsolutePath().normalize();
    }

    public ResumeStatus getStatus(String authenticatedEmail) {
        User user = userService.requireByEmail(authenticatedEmail);
        return new ResumeStatus(user.getResumeStorageKey() != null, user.getResumeFileName());
    }

    public ResumeUploadResult upload(MultipartFile file, String authenticatedEmail) throws IOException {
        if (authenticatedEmail == null || authenticatedEmail.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
        }

        ValidatedResume validatedResume = fileValidator.validate(file);
        User user = userService.requireByEmail(authenticatedEmail);
        ExtractedCandidateProfile profile = resumeParser.parse(
                validatedResume.content(), validatedResume.documentType());
        String storageKey = UUID.randomUUID() + "." + validatedResume.extension();
        Path destination = storageDirectory.resolve(storageKey).normalize();
        if (!destination.startsWith(storageDirectory)) {
            throw new IllegalStateException("Generated resume path is outside the configured storage directory.");
        }

        Files.createDirectories(storageDirectory);
        Files.write(destination, validatedResume.content(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);

        String previousStorageKey = user.getResumeStorageKey();
        user.setResumeStorageKey(storageKey);
        user.setResumeFileName(validatedResume.originalFileName());
        try {
            userService.save(user);
        } catch (RuntimeException exception) {
            Files.deleteIfExists(destination);
            throw exception;
        }

        deletePreviousResume(previousStorageKey);
        return new ResumeUploadResult("uploaded", user.getResumeFileName(), profile);
    }

    private void deletePreviousResume(String previousStorageKey) {
        if (previousStorageKey == null || previousStorageKey.isBlank())
            return;
        Path previousFile = storageDirectory.resolve(previousStorageKey).normalize();
        if (!previousFile.startsWith(storageDirectory))
            return;
        try {
            Files.deleteIfExists(previousFile);
        } catch (IOException exception) {
            LOGGER.warn("Could not remove replaced resume file {}", previousStorageKey, exception);
        }
    }

    public record ResumeStatus(boolean uploaded, String fileName) {
    }

    public record ResumeUploadResult(String status, String fileName, ExtractedCandidateProfile profile) {
    }
}