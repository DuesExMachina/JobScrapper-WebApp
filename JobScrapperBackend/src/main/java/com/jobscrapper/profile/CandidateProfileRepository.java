package com.jobscrapper.profile;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.jobscrapper.user.User;

public interface CandidateProfileRepository extends JpaRepository<CandidateProfile, Long> {

	Optional<CandidateProfile> findByUser(User user);
}