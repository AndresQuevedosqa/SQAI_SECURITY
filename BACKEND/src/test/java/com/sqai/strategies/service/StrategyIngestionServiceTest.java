package com.sqai.strategies.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("TEST-02 StrategyIngestionService validations/extraction")
class StrategyIngestionServiceTest {

    private StrategyIngestionService service;

    @BeforeEach
    void setUp() {
        service = new StrategyIngestionService();
        ReflectionTestUtils.setField(service, "minInputChars", 150);
        ReflectionTestUtils.setField(service, "maxInputChars", 12000);
        ReflectionTestUtils.setField(service, "maxExtractedChars", 50000);
        ReflectionTestUtils.setField(service, "maxFileSizeBytes", 10L * 1024L * 1024L);
    }

    @Test
    void validateInputText_rejectsEmpty() {
        assertThrows(StrategyService.InputValidationException.class,
            () -> service.validateInputText("   "));
    }

    @Test
    void validateInputText_rejectsShortInput() {
        assertThrows(StrategyService.InputValidationException.class,
            () -> service.validateInputText("a".repeat(149)));
    }

    @Test
    void validateInputText_rejectsTooLongInput() {
        assertThrows(StrategyService.InputValidationException.class,
            () -> service.validateInputText("a".repeat(12001)));
    }

    @Test
    void validateInputText_acceptsValidInput() {
        assertDoesNotThrow(() -> service.validateInputText("a".repeat(300)));
    }

    @Test
    void validateAndExtractFile_rejectsInvalidDeclaredType() {
        MockMultipartFile file = new MockMultipartFile(
            "inputFile", "image.png", "image/png", new byte[]{1, 2, 3, 4}
        );

        assertThrows(StrategyService.FileValidationException.class,
            () -> service.validateAndExtractFile(file));
    }

    @Test
    void validateAndExtractFile_rejectsTooLargeFile() {
        byte[] payload = new byte[(10 * 1024 * 1024) + 1];
        MockMultipartFile file = new MockMultipartFile(
            "inputFile", "huge.txt", "text/plain", payload
        );

        assertThrows(StrategyService.FileValidationException.class,
            () -> service.validateAndExtractFile(file));
    }

    @Test
    void validateAndExtractFile_rejectsMimeMagicMismatch() {
        byte[] txt = "texto plano".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
            "inputFile", "fake.pdf", "application/pdf", txt
        );

        assertThrows(StrategyService.FileValidationException.class,
            () -> service.validateAndExtractFile(file));
    }

    @Test
    void validateAndExtractFile_rejectsExtractedTextOverLimit() {
        byte[] txt = "a".repeat(50001).getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile(
            "inputFile", "large.txt", "text/plain", txt
        );

        assertThrows(StrategyService.FileValidationException.class,
            () -> service.validateAndExtractFile(file));
    }

    @Test
    void validateAndExtractFile_extractsTxt() {
        String content = "Texto de prueba TXT para StrategyIngestionService";
        MockMultipartFile file = new MockMultipartFile(
            "inputFile", "sample.txt", "text/plain", content.getBytes(StandardCharsets.UTF_8)
        );

        String extracted = service.validateAndExtractFile(file);

        assertTrue(extracted.contains("StrategyIngestionService"));
    }

    @Test
    void validateAndExtractFile_extractsPdf() throws Exception {
        byte[] pdfBytes = createPdfBytes("Contenido PDF QA Strategy");
        MockMultipartFile file = new MockMultipartFile(
            "inputFile", "sample.pdf", "application/pdf", pdfBytes
        );

        String extracted = service.validateAndExtractFile(file);

        assertTrue(extracted.contains("Contenido PDF QA Strategy"));
    }

    @Test
    void validateAndExtractFile_extractsDocx() throws Exception {
        byte[] docxBytes = createDocxBytes("Contenido DOCX QA Strategy");
        MockMultipartFile file = new MockMultipartFile(
            "inputFile", "sample.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", docxBytes
        );

        String extracted = service.validateAndExtractFile(file);

        assertTrue(extracted.contains("Contenido DOCX QA Strategy"));
    }

    private byte[] createPdfBytes(String text) throws Exception {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);

            try (PDPageContentStream contentStream = new PDPageContentStream(document, page)) {
                contentStream.beginText();
                contentStream.setFont(PDType1Font.HELVETICA, 12);
                contentStream.newLineAtOffset(72, 720);
                contentStream.showText(text);
                contentStream.endText();
            }

            document.save(out);
            return out.toByteArray();
        }
    }

    private byte[] createDocxBytes(String text) throws Exception {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph paragraph = document.createParagraph();
            XWPFRun run = paragraph.createRun();
            run.setText(text);
            document.write(out);
            return out.toByteArray();
        }
    }
}
