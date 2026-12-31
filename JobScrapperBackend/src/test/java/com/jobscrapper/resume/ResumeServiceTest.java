package com.jobscrapper.resume;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import com.jobscrapper.user.User;
import com.jobscrapper.user.UserService;

class ResumeServiceTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void uploadStoresValidatedFileAgainstAuthenticatedUser() throws Exception {
        String authenticatedEmail = "owner@example.com";
        byte[] pdf = "%PDF-1.7\nresume contents\n%%EOF".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile("file", "candidate.pdf", "application/pdf", pdf);
        User owner = new User();
        owner.setEmail(authenticatedEmail);
        owner.setRole("USER");

        UserService userService = org.mockito.Mockito.mock(UserService.class);
        when(userService.requireByEmail(authenticatedEmail)).thenReturn(owner);
        when(userService.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ResumeFileValidator validator = new ResumeFileValidator(DataSize.ofMegabytes(10), DataSize.ofMegabytes(50));
        ResumeService resumeService = new ResumeService(userService, validator, temporaryDirectory.toString());

        ResumeService.ResumeUploadResult result = resumeService.upload(file, authenticatedEmail);

        assertEquals("uploaded", result.status());
        assertEquals("candidate.pdf", result.fileName());
        assertEquals("candidate.pdf", owner.getResumeFileName());
        assertTrue(owner.getResumeStorageKey().endsWith(".pdf"));
        assertArrayEquals(pdf, Files.readAllBytes(temporaryDirectory.resolve(owner.getResumeStorageKey())));
        verify(userService).requireByEmail(authenticatedEmail);
        verify(userService).save(owner);
    }
}