package com.jobscrapper.resume;

public record ValidatedResume(
		byte[] content,
		String originalFileName,
		String extension,
		ResumeDocumentType documentType) {
}