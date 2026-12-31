package com.jobscrapper.resume;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

import com.jobscrapper.profile.CandidateProfile;
import com.jobscrapper.profile.CandidateProfileService;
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
        ResumeParser resumeParser = org.mockito.Mockito.mock(ResumeParser.class);
        CandidateProfileService candidateProfileService = mock(CandidateProfileService.class);
        when(userService.requireByEmail(authenticatedEmail)).thenReturn(owner);
        ExtractedCandidateProfile profile = new ExtractedCandidateProfile(
                "Candidate Name", "owner@example.com", null, null,
                java.util.List.of("Java"), 4.0, java.util.List.of(), java.util.List.of("Engineer"),
                java.util.List.of("Example Corp"), java.util.List.of(), java.util.List.of(), java.util.List.of(),
                "Backend engineer");
        when(resumeParser.parse(pdf, ResumeDocumentType.PDF)).thenReturn(profile);
        ResumeFileValidator validator = new ResumeFileValidator(DataSize.ofMegabytes(10), DataSize.ofMegabytes(50));
        ResumeService resumeService = new ResumeService(userService, validator, resumeParser, candidateProfileService);

        ResumeService.ResumeUploadResult result = resumeService.upload(file, authenticatedEmail);

        assertEquals("uploaded", result.status());
        assertEquals("candidate.pdf", result.fileName());
        assertEquals(profile, result.profile());
        assertTrue(isDirectoryEmpty(temporaryDirectory));
        verify(userService).requireByEmail(authenticatedEmail);
        verify(resumeParser).parse(pdf, ResumeDocumentType.PDF);
        verify(candidateProfileService).saveExtractedProfile(owner, "candidate.pdf", profile);
    }

    @Test
    void resumeStatusUsesSavedProfileMetadata() {
        String authenticatedEmail = "owner@example.com";
        User owner = new User();
        owner.setEmail(authenticatedEmail);
        CandidateProfile profile = mock(CandidateProfile.class);
        UserService userService = mock(UserService.class);
        CandidateProfileService candidateProfileService = mock(CandidateProfileService.class);
        when(userService.requireByEmail(authenticatedEmail)).thenReturn(owner);
        when(candidateProfileService.findByUser(owner)).thenReturn(java.util.Optional.of(profile));
        when(profile.getSourceFileName()).thenReturn("candidate.pdf");

        ResumeService resumeService = new ResumeService(
                userService,
                new ResumeFileValidator(DataSize.ofMegabytes(10), DataSize.ofMegabytes(50)),
                mock(ResumeParser.class),
                candidateProfileService);

        ResumeService.ResumeStatus status = resumeService.getStatus(authenticatedEmail);

        assertEquals(true, status.uploaded());
        assertEquals("candidate.pdf", status.fileName());
    }

    @Test
    void parseFailureDoesNotSaveProfileAndClearsSourceBytes() throws Exception {
        String authenticatedEmail = "owner@example.com";
        byte[] pdf = "%PDF-1.7\nresume contents\n%%EOF".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile("file", "candidate.pdf", "application/pdf", pdf);
        User owner = new User();
        UserService userService = mock(UserService.class);
        ResumeParser resumeParser = mock(ResumeParser.class);
        CandidateProfileService profileService = mock(CandidateProfileService.class);
        when(userService.requireByEmail(authenticatedEmail)).thenReturn(owner);
        when(resumeParser.parse(any(), any())).thenThrow(new java.io.IOException("corrupt resume"));
        ResumeService resumeService = new ResumeService(
                userService,
                new ResumeFileValidator(DataSize.ofMegabytes(10), DataSize.ofMegabytes(50)),
                resumeParser,
                profileService);

        org.junit.jupiter.api.Assertions.assertThrows(
                java.io.IOException.class,
                () -> resumeService.upload(file, authenticatedEmail));

        assertTrue(java.util.Arrays.equals(new byte[pdf.length], file.getBytes()));
        verify(profileService, never()).saveExtractedProfile(any(), any(), any());
    }

    private boolean isDirectoryEmpty(Path directory) throws Exception {
        try (var files = Files.list(directory)) {
            return files.findAny().isEmpty();
        }
    }
}