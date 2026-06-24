package com.sqai.strategies.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class StrategyIngestionService {

    private static final String MIME_PDF = "application/pdf";
    private static final String MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
    private static final String MIME_TXT = "text/plain";

    @Value("${strategy.input.min-chars:150}")
    private int minInputChars;

    @Value("${strategy.input.max-chars:12000}")
    private int maxInputChars;

    @Value("${strategy.input.max-extracted-chars:50000}")
    private int maxExtractedChars;

    @Value("${strategy.attachments.max-size-bytes:10485760}")
    private long maxFileSizeBytes;

    public void validateInputText(String input) {
        if (!StringUtils.hasText(input)) {
            throw new StrategyService.InputValidationException("El campo de entrada es obligatorio");
        }

        int len = input.trim().length();
        if (len < minInputChars) {
            throw new StrategyService.InputValidationException(
                "El input tiene " + len + " caracteres, mínimo requerido: " + minInputChars);
        }
        if (len > maxInputChars) {
            throw new StrategyService.InputValidationException(
                "El input supera el máximo permitido de " + maxInputChars + " caracteres");
        }
    }

    public String validateAndExtractFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return "";
        }

        if (file.getSize() > maxFileSizeBytes) {
            throw new StrategyService.FileValidationException("El archivo supera el tamaño máximo permitido");
        }

        try {
            byte[] bytes = file.getBytes();
            String declaredType = normalizeMime(file.getContentType());
            String detectedType = detectMimeByMagicBytes(bytes);

            if (!isAllowedMime(declaredType)) {
                throw new StrategyService.FileValidationException("Formato de archivo no permitido: " + file.getContentType());
            }
            if (!declaredType.equals(detectedType)) {
                throw new StrategyService.FileValidationException(
                    "El contenido del archivo no coincide con el tipo declarado: " + file.getContentType());
            }

            String extracted = extractTextByMime(detectedType, bytes);
            if (extracted.trim().length() > maxExtractedChars) {
                throw new StrategyService.FileValidationException(
                    "El texto extraído supera el máximo permitido de " + maxExtractedChars + " caracteres");
            }

            return extracted;
        } catch (IOException ex) {
            throw new StrategyService.FileValidationException("No se pudo procesar el archivo adjunto");
        }
    }

    private String extractTextByMime(String mime, byte[] bytes) throws IOException {
        if (MIME_PDF.equals(mime)) {
            try (PDDocument document = PDDocument.load(bytes)) {
                return new PDFTextStripper().getText(document);
            }
        }

        if (MIME_DOCX.equals(mime)) {
            try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(bytes))) {
                return doc.getParagraphs().stream()
                    .map(p -> p.getText() == null ? "" : p.getText())
                    .reduce("", (a, b) -> a + "\n" + b)
                    .trim();
            }
        }

        return new String(bytes, StandardCharsets.UTF_8);
    }

    private String detectMimeByMagicBytes(byte[] bytes) throws IOException {
        if (isPdf(bytes)) {
            return MIME_PDF;
        }
        if (isDocx(bytes)) {
            return MIME_DOCX;
        }
        if (isLikelyText(bytes)) {
            return MIME_TXT;
        }

        throw new StrategyService.FileValidationException("Formato de archivo no permitido por contenido (magic bytes)");
    }

    private boolean isAllowedMime(String mime) {
        return MIME_PDF.equals(mime) || MIME_DOCX.equals(mime) || MIME_TXT.equals(mime);
    }

    private String normalizeMime(String mime) {
        return mime == null ? "" : mime.trim().toLowerCase();
    }

    private boolean isPdf(byte[] bytes) {
        return bytes.length >= 5
            && bytes[0] == '%'
            && bytes[1] == 'P'
            && bytes[2] == 'D'
            && bytes[3] == 'F'
            && bytes[4] == '-';
    }

    private boolean isDocx(byte[] bytes) throws IOException {
        // DOCX es un ZIP que contiene al menos [Content_Types].xml y word/document.xml
        if (bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K') {
            return false;
        }

        Set<String> entries = new HashSet<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entries.add(entry.getName());
                if (entries.contains("[Content_Types].xml") && entries.contains("word/document.xml")) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isLikelyText(byte[] bytes) {
        if (bytes.length == 0) {
            return true;
        }

        int printableOrWhitespace = 0;
        for (byte b : bytes) {
            int c = b & 0xFF;
            if (c == 0) {
                return false;
            }
            if (c == 9 || c == 10 || c == 13 || (c >= 32 && c <= 126) || c >= 160) {
                printableOrWhitespace++;
            }
        }

        double ratio = (double) printableOrWhitespace / (double) bytes.length;
        return ratio > 0.90;
    }
}
