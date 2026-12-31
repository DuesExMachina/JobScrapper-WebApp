package com.jobscrapper.resume;

import java.security.Principal;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/orchestrator/resume")
public class ResumeController {

	private final ResumeService resumeService;

	public ResumeController(ResumeService resumeService) {
		this.resumeService = resumeService;
	}

	@GetMapping
	public ResumeService.ResumeStatus getResume(Principal principal) {
		return resumeService.getStatus(authenticatedEmail(principal));
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResumeService.ResumeUploadResult uploadResume(
			@RequestParam("file") MultipartFile file,
			Principal principal) throws java.io.IOException {
		return resumeService.upload(file, authenticatedEmail(principal));
	}

	private String authenticatedEmail(Principal principal) {
		if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required.");
		}
		return principal.getName();
	}
}