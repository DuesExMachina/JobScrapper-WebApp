package com.jobscrapper.resume;

import java.io.IOException;
import java.util.Arrays;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.jobscrapper.profile.CandidateProfile;
import com.jobscrapper.profile.CandidateProfileService;
import com.jobscrapper.user.User;
import com.jobscrapper.user.UserService;

@Service
public class ResumeService {

    private final UserService userService;
    private final ResumeFileValidator fileValidator;
    private final ResumeParser resumeParser;
    private final CandidateProfileService candidateProfileService;

    public ResumeService(
            UserService userService,
            ResumeFileValidator fileValidator,
            ResumeParser resumeParser,
            CandidateProfileService candidateProfileService) {
        this.userService = userService;
        this.fileValidator = fileValidator;
        this.resumeParser = resumeParser;
        this.candidateProfileService = candidateProfileService;
    }

    public ResumeStatus getStatus(String authenticatedEmail) {
        User user = userService.requireByEmail(authenticatedEmail);
        Optional<CandidateProfile> profile = candidateProfileService.findByUser(user);
        return new ResumeStatus(profile.isPresent(), profile.map(CandidateProfile::getSourceFileName).orElse(null));
    }

    public ResumeUploadResult upload(MultipartFile file, String authenticatedEmail) throws IOException {
        if (authenticatedEmail == null || authenticatedEmail.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
        }

        ValidatedResume validatedResume = fileValidator.validate(file);
        User user = userService.requireByEmail(authenticatedEmail);
        ExtractedCandidateProfile profile;
        try {
            profile = resumeParser.parse(validatedResume.content(), validatedResume.documentType());
        } finally {
            Arrays.fill(validatedResume.content(), (byte) 0);
        }

        if (!containsExtractedData(profile)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "No candidate information could be extracted from this resume.");
        }

        candidateProfileService.saveExtractedProfile(user, validatedResume.originalFileName(), profile);
        return new ResumeUploadResult("uploaded", validatedResume.originalFileName(), profile);
    }

    private boolean containsExtractedData(ExtractedCandidateProfile profile) {
        return hasText(profile.fullName()) || hasText(profile.email()) || hasText(profile.phone())
                || hasText(profile.location()) || hasText(profile.summary())
                || !profile.skills().isEmpty() || !profile.workExperience().isEmpty()
                || !profile.designations().isEmpty() || !profile.companies().isEmpty()
                || !profile.education().isEmpty() || !profile.certifications().isEmpty()
                || !profile.projects().isEmpty();
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    public record ResumeStatus(boolean uploaded, String fileName) {
    }

    public record ResumeUploadResult(String status, String fileName, ExtractedCandidateProfile profile) {
    }
}