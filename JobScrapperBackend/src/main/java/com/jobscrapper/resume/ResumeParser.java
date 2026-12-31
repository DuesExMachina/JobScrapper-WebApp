package com.jobscrapper.resume;

import java.io.IOException;

public interface ResumeParser {

	ExtractedCandidateProfile parse(byte[] document, ResumeDocumentType documentType) throws IOException;
}