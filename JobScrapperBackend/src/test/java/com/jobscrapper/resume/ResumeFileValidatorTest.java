package com.jobscrapper.resume;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;
import org.springframework.web.server.ResponseStatusException;

class ResumeFileValidatorTest {

	private final ResumeFileValidator validator = new ResumeFileValidator(
			DataSize.ofMegabytes(10), DataSize.ofMegabytes(50));

	@Test
	void acceptsPdfWithPdfContentAndMediaType() throws IOException {
		MockMultipartFile file = new MockMultipartFile(
				"file", "resume.pdf", "application/pdf", pdfBytes());

		ValidatedResume result = validator.validate(file);

		assertEquals(ResumeDocumentType.PDF, result.documentType());
		assertEquals("resume.pdf", result.originalFileName());
	}

	@Test
	void rejectsPdfExtensionWithNonPdfContent() {
		MockMultipartFile file = new MockMultipartFile(
				"file", "resume.pdf", "application/pdf", "not a pdf".getBytes(StandardCharsets.UTF_8));

		assertThrows(ResponseStatusException.class, () -> validator.validate(file));
	}

	@Test
	void rejectsMismatchedPdfMediaType() {
		MockMultipartFile file = new MockMultipartFile(
				"file", "resume.pdf", "text/plain", pdfBytes());

		assertThrows(ResponseStatusException.class, () -> validator.validate(file));
	}

	@Test
	void acceptsDocxPackageWithRequiredOfficeEntries() throws IOException {
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"resume.docx",
				"application/vnd.openxmlformats-officedocument.wordprocessingml.document",
				docxBytes());

		ValidatedResume result = validator.validate(file);

		assertEquals(ResumeDocumentType.DOCX, result.documentType());
	}

	@Test
	void rejectsFakeDocxZip() {
		MockMultipartFile file = new MockMultipartFile(
				"file", "resume.docx", "application/zip", new byte[] { 0x50, 0x4b, 0x03, 0x04 });

		assertThrows(ResponseStatusException.class, () -> validator.validate(file));
	}

	@Test
	void rejectsFilesAboveConfiguredSize() {
		ResumeFileValidator smallLimitValidator = new ResumeFileValidator(
				DataSize.ofBytes(10), DataSize.ofBytes(100));
		MockMultipartFile file = new MockMultipartFile(
				"file", "resume.pdf", "application/pdf", new byte[11]);

		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> smallLimitValidator.validate(file));

		assertEquals(413, exception.getStatusCode().value());
	}

	private byte[] pdfBytes() {
		return "%PDF-1.7\nminimal test PDF\n%%EOF".getBytes(StandardCharsets.US_ASCII);
	}

	private byte[] docxBytes() throws IOException {
		ByteArrayOutputStream output = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(output)) {
			zip.putNextEntry(new ZipEntry("[Content_Types].xml"));
			zip.write("<Types/>".getBytes(StandardCharsets.UTF_8));
			zip.closeEntry();
			zip.putNextEntry(new ZipEntry("word/document.xml"));
			zip.write("<document/>".getBytes(StandardCharsets.UTF_8));
			zip.closeEntry();
		}
		return output.toByteArray();
	}
}