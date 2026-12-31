package com.jobscrapper.profile;

import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.jobscrapper.resume.ExtractedCandidateProfile;
import com.jobscrapper.user.User;

class CandidateProfileServiceTest {

	@Test
	void savesAllExtractedFieldsForTheOwningUser() {
		User owner = new User();
		owner.setEmail("owner@example.com");
		CandidateProfileRepository repository = org.mockito.Mockito.mock(CandidateProfileRepository.class);
		when(repository.findByUser(owner)).thenReturn(Optional.empty());
		when(repository.save(any(CandidateProfile.class))).thenAnswer(invocation -> invocation.getArgument(0));
		CandidateProfileService service = new CandidateProfileService(repository);
		ExtractedCandidateProfile extracted = new ExtractedCandidateProfile(
				"Candidate Name", "resume@example.com", "555-0100", "Toronto",
				List.of("Java", "Spring"), 6.5,
				List.of(new ExtractedCandidateProfile.WorkExperience("Developer", "Example Co", "2019 - 2025", "Built APIs")),
				List.of("Developer"), List.of("Example Co"), List.of("BSc Computer Science"),
				List.of("Cloud Certificate"), List.of("Resume Parser"), "Backend developer");

		CandidateProfile saved = service.saveExtractedProfile(owner, "resume.pdf", extracted);

		assertSame(owner, saved.getUser());
		assertEquals("resume.pdf", saved.getSourceFileName());
		assertEquals("Candidate Name", saved.getFullName());
		assertEquals("resume@example.com", saved.getEmail());
		assertEquals(List.of("Java", "Spring"), saved.getSkills());
		assertEquals(new BigDecimal("6.5"), saved.getTotalExperienceYears());
		assertEquals("Example Co", saved.getWorkExperience().getFirst().company());
		assertEquals(List.of("BSc Computer Science"), saved.getEducation());
		assertEquals(List.of("Cloud Certificate"), saved.getCertifications());
		assertEquals(List.of("Resume Parser"), saved.getProjects());
		verify(repository).save(saved);
	}

	@Test
	void updatesExistingProfileInsteadOfCreatingAnother() {
		User owner = new User();
		CandidateProfile existing = new CandidateProfile();
		CandidateProfileRepository repository = org.mockito.Mockito.mock(CandidateProfileRepository.class);
		when(repository.findByUser(owner)).thenReturn(Optional.of(existing));
		when(repository.save(existing)).thenReturn(existing);
		CandidateProfileService service = new CandidateProfileService(repository);
		ExtractedCandidateProfile extracted = new ExtractedCandidateProfile(
				null, null, null, null, List.of("Updated Skill"), null, List.of(), List.of(),
				List.of(), List.of(), List.of(), List.of(), null);

		CandidateProfile saved = service.saveExtractedProfile(owner, "new-resume.docx", extracted);

		assertSame(existing, saved);
		assertEquals("new-resume.docx", saved.getSourceFileName());
		assertEquals(List.of("Updated Skill"), saved.getSkills());
		verify(repository).save(existing);
	}
}