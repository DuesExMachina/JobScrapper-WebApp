package com.jobscrapper.resume;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ResumeProfileExtractorTest {

    private final ResumeProfileExtractor extractor = new ResumeProfileExtractor();

    @Test
    void extractsCandidateProfileFieldsFromCommonResumeSections() {
        String resume = """
                Jordan Lee
                jordan.lee@example.com | +1 415-555-0182
                Location: San Francisco, CA

                PROFESSIONAL SUMMARY
                Backend engineer focused on reliable services and data platforms.

                SKILLS
                Java, Spring Boot, PostgreSQL, AWS, Docker

                WORK EXPERIENCE
                Senior Software Engineer at Northwind Labs
                Jan 2021 - Present
                - Designed backend APIs and database services.
                Software Engineer | Contoso Inc
                Jun 2018 - Dec 2020
                - Built internal data processing tools.

                EDUCATION
                B.S. Computer Science, State University, 2018

                CERTIFICATIONS
                AWS Certified Developer - Associate

                PROJECTS
                Open-source job tracker - Built a Java and PostgreSQL application.
                """;

        ExtractedCandidateProfile profile = extractor.extract(resume);

        assertEquals("Jordan Lee", profile.fullName());
        assertEquals("jordan.lee@example.com", profile.email());
        assertEquals("+1 415-555-0182", profile.phone());
        assertEquals("San Francisco, CA", profile.location());
        assertTrue(profile.skills().contains("Java"));
        assertTrue(profile.skills().contains("Spring Boot"));
        assertNotNull(profile.totalExperienceYears());
        assertTrue(profile.totalExperienceYears() >= 8.0);
        assertEquals(2, profile.workExperience().size());
        assertTrue(profile.designations().contains("Senior Software Engineer"));
        assertTrue(profile.companies().contains("Northwind Labs"));
        assertTrue(profile.education().getFirst().contains("Computer Science"));
        assertTrue(profile.certifications().getFirst().contains("AWS Certified Developer"));
        assertTrue(profile.projects().getFirst().contains("Open-source job tracker"));
        assertTrue(profile.summary().contains("reliable services"));
    }
}