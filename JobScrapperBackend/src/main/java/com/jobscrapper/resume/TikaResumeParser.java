package com.jobscrapper.resume;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import org.apache.tika.exception.TikaException;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.parser.AutoDetectParser;
import org.apache.tika.parser.ParseContext;
import org.apache.tika.sax.BodyContentHandler;
import org.springframework.stereotype.Component;
import org.xml.sax.SAXException;

@Component
public class TikaResumeParser implements ResumeParser {

    private static final int MAX_EXTRACTED_CHARACTERS = 500_000;
    private final ResumeProfileExtractor profileExtractor;

    public TikaResumeParser(ResumeProfileExtractor profileExtractor) {
        this.profileExtractor = profileExtractor;
    }

    @Override
    public ExtractedCandidateProfile parse(byte[] document, ResumeDocumentType documentType) throws IOException {
        if (document == null || document.length == 0) {
            throw new IOException("Resume document is empty.");
        }

        AutoDetectParser parser = new AutoDetectParser();
        BodyContentHandler handler = new BodyContentHandler(MAX_EXTRACTED_CHARACTERS);
        Metadata metadata = new Metadata();
        metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY,
                "resume." + (documentType == ResumeDocumentType.PDF ? "pdf" : "docx"));
        try (ByteArrayInputStream input = new ByteArrayInputStream(document)) {
            parser.parse(input, handler, metadata, new ParseContext());
        } catch (SAXException | TikaException exception) {
            throw new IOException("Could not extract text from the resume document.", exception);
        }
        return profileExtractor.extract(handler.toString());
    }
}