package com.jobscrapper.resume;

import java.util.List;

public record ExtractedCandidateProfile(
        String fullName,
        String email,
        String phone,
        String location,
        List<String> skills,
        Double totalExperienceYears,
        List<WorkExperience> workExperience,
        List<String> designations,
        List<String> companies,
        List<String> education,
        List<String> certifications,
        List<String> projects,
        String summary) {

    public ExtractedCandidateProfile {
        skills = List.copyOf(skills);
        workExperience = List.copyOf(workExperience);
        designations = List.copyOf(designations);
        companies = List.copyOf(companies);
        education = List.copyOf(education);
        certifications = List.copyOf(certifications);
        projects = List.copyOf(projects);
    }

    public record WorkExperience(String designation, String company, String period, String description) {
    }
}