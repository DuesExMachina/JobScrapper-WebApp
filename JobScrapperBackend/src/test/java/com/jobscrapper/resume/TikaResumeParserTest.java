package com.jobscrapper.resume;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

class TikaResumeParserTest {

    private final TikaResumeParser parser = new TikaResumeParser(new ResumeProfileExtractor());

    @Test
    void extractsTextFromPdf() throws Exception {
        ExtractedCandidateProfile profile = parser.parse(pdfDocument(), ResumeDocumentType.PDF);

        assertEquals("Jordan Lee", profile.fullName());
        assertEquals("jordan.lee@example.com", profile.email());
        assertEquals("Java", profile.skills().getFirst());
    }

    @Test
    void extractsTextFromDocx() throws Exception {
        ExtractedCandidateProfile profile = parser.parse(docxDocument(), ResumeDocumentType.DOCX);

        assertEquals("Jordan Lee", profile.fullName());
        assertEquals("jordan.lee@example.com", profile.email());
        assertEquals("Java", profile.skills().getFirst());
    }

    private byte[] pdfDocument() throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(50, 700);
                content.showText("Jordan Lee");
                content.newLineAtOffset(0, -20);
                content.showText("jordan.lee@example.com");
                content.newLineAtOffset(0, -20);
                content.showText("Skills: Java");
                content.endText();
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private byte[] docxDocument() throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            addEntry(zip, "[Content_Types].xml",
                    """
                            <?xml version="1.0" encoding="UTF-8"?>
                            <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                            <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                            <Default Extension="xml" ContentType="application/xml"/>
                            <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
                            </Types>
                            """);
            addEntry(zip, "_rels/.rels",
                    """
                            <?xml version="1.0" encoding="UTF-8"?>
                            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                            <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
                            </Relationships>
                            """);
            addEntry(zip, "word/document.xml", """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                    <w:body>
                    <w:p><w:r><w:t>Jordan Lee</w:t></w:r></w:p>
                    <w:p><w:r><w:t>jordan.lee@example.com</w:t></w:r></w:p>
                    <w:p><w:r><w:t>Skills: Java</w:t></w:r></w:p>
                    </w:body></w:document>
                    """);
        }
        return output.toByteArray();
    }

    private void addEntry(ZipOutputStream zip, String path, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}