package com.jobscrapper.profile;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.jobscrapper.resume.ExtractedCandidateProfile;
import com.jobscrapper.user.User;

@Service
@Transactional
public class CandidateProfileService {

	private final CandidateProfileRepository profileRepository;

	public CandidateProfileService(CandidateProfileRepository profileRepository) {
		this.profileRepository = profileRepository;
	}

	public CandidateProfile saveExtractedProfile(
			User user,
			String sourceFileName,
			ExtractedCandidateProfile extracted) {
		CandidateProfile profile = profileRepository.findByUser(user).orElseGet(CandidateProfile::new);
		profile.setUser(user);
		profile.setSourceFileName(sourceFileName);
		profile.setFullName(extracted.fullName());
		profile.setEmail(extracted.email());
		profile.setPhone(extracted.phone());
		profile.setLocation(extracted.location());
		profile.setSkills(new ArrayList<>(extracted.skills()));
		profile.setTotalExperienceYears(extracted.totalExperienceYears() == null
				? null
				: BigDecimal.valueOf(extracted.totalExperienceYears()));
		profile.setWorkExperience(extracted.workExperience().stream()
				.map(item -> new CandidateProfile.WorkExperienceEntry(
						item.designation(), item.company(), item.period(), item.description()))
				.toList());
		profile.setDesignations(new ArrayList<>(extracted.designations()));
		profile.setCompanies(new ArrayList<>(extracted.companies()));
		profile.setEducation(new ArrayList<>(extracted.education()));
		profile.setCertifications(new ArrayList<>(extracted.certifications()));
		profile.setProjects(new ArrayList<>(extracted.projects()));
		profile.setSummary(extracted.summary());
		return profileRepository.save(profile);
	}

	@Transactional(readOnly = true)
	public Optional<CandidateProfile> findByUser(User user) {
		return profileRepository.findByUser(user);
	}
}