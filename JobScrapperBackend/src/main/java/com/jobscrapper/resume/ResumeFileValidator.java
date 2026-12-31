package com.jobscrapper.resume;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ResumeFileValidator {

    private static final String PDF_MEDIA_TYPE = "application/pdf";
    private static final String DOCX_MEDIA_TYPE = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    private static final Set<String> GENERIC_MEDIA_TYPES = Set.of("application/octet-stream");
    private static final long MAX_ZIP_ENTRIES = 1000;

    private final long maximumFileSize;
    private final long maximumExpandedSize;

    public ResumeFileValidator(
            @Value("${app.resume.max-file-size:10MB}") DataSize maximumFileSize,
            @Value("${app.resume.max-expanded-size:50MB}") DataSize maximumExpandedSize) {
        this.maximumFileSize = maximumFileSize.toBytes();
        this.maximumExpandedSize = maximumExpandedSize.toBytes();
    }

    public ValidatedResume validate(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw badRequest("Choose a non-empty PDF or DOCX file.");
        }
        if (file.getSize() > maximumFileSize) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                    "Resume exceeds the maximum permitted size.");
        }

        String originalFileName = safeFileName(file.getOriginalFilename());
        int extensionSeparator = originalFileName.lastIndexOf('.');
        if (extensionSeparator < 1) {
            throw badRequest("Choose a non-empty PDF or DOCX file.");
        }
        String extension = originalFileName.substring(extensionSeparator + 1).toLowerCase(Locale.ROOT);
        String contentType = file.getContentType();
        if (contentType == null || contentType.isBlank()) {
            throw badRequest("Resume content type is required.");
        }
        contentType = contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);

        byte[] content = file.getBytes();
        if (content.length == 0) {
            throw badRequest("Choose a non-empty PDF or DOCX file.");
        }
        if (content.length > maximumFileSize) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                    "Resume exceeds the maximum permitted size.");
        }

        if ("pdf".equals(extension)) {
            validatePdf(contentType, content);
            return new ValidatedResume(content, originalFileName, extension, ResumeDocumentType.PDF);
        }
        if ("docx".equals(extension)) {
            validateDocx(contentType, content);
            return new ValidatedResume(content, originalFileName, extension, ResumeDocumentType.DOCX);
        }
        throw badRequest("Choose a non-empty PDF or DOCX file.");
    }

    private void validatePdf(String contentType, byte[] content) {
        if (!PDF_MEDIA_TYPE.equals(contentType) && !GENERIC_MEDIA_TYPES.contains(contentType)) {
            throw badRequest("File content type does not match a PDF resume.");
        }
        if (!containsPdfHeader(content) || !containsPdfEndMarker(content)) {
            throw badRequest("Uploaded file is not a valid PDF document.");
        }
    }

    private void validateDocx(String contentType, byte[] content) {
        boolean supportedContentType = DOCX_MEDIA_TYPE.equals(contentType)
                || "application/zip".equals(contentType)
                || GENERIC_MEDIA_TYPES.contains(contentType);
        if (!supportedContentType) {
            throw badRequest("File content type does not match a DOCX resume.");
        }
        if (!containsDocxPackage(content)) {
            throw badRequest("Uploaded file is not a valid DOCX document.");
        }
    }

    private boolean containsPdfHeader(byte[] content) {
        byte[] header = "%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        int scanLimit = Math.min(content.length - header.length, 1024);
        for (int offset = 0; offset <= scanLimit; offset++) {
            boolean matches = true;
            for (int index = 0; index < header.length; index++) {
                if (content[offset + index] != header[index]) {
                    matches = false;
                    break;
                }
            }
            if (matches)
                return true;
        }
        return false;
    }

    private boolean containsPdfEndMarker(byte[] content) {
        byte[] marker = "%%EOF".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        int start = Math.max(0, content.length - 1024);
        for (int offset = start; offset <= content.length - marker.length; offset++) {
            boolean matches = true;
            for (int index = 0; index < marker.length; index++) {
                if (content[offset + index] != marker[index]) {
                    matches = false;
                    break;
                }
            }
            if (matches)
                return true;
        }
        return false;
    }

    private boolean containsDocxPackage(byte[] content) {
        boolean hasContentTypes = false;
        boolean hasDocumentBody = false;
        long expandedBytes = 0;
        long entryCount = 0;
        byte[] buffer = new byte[8192];

        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (++entryCount > MAX_ZIP_ENTRIES)
                    return false;
                hasContentTypes |= "[Content_Types].xml".equals(entry.getName());
                hasDocumentBody |= "word/document.xml".equals(entry.getName());
                int read;
                while ((read = zip.read(buffer)) != -1) {
                    expandedBytes += read;
                    if (expandedBytes > maximumExpandedSize) {
                        throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                                "Expanded DOCX content exceeds the permitted size.");
                    }
                }
                zip.closeEntry();
            }
        } catch (IOException exception) {
            return false;
        }
        return hasContentTypes && hasDocumentBody;
    }

    private String safeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw badRequest("Resume filename is required.");
        }
        String normalized = fileName.replace('\\', '/');
        return normalized.substring(normalized.lastIndexOf('/') + 1);
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}