package com.sqai.strategies.service;

import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.springframework.stereotype.Service;
import java.io.InputStream;

@Service
public class FileParsingService {
    private final Tika tika = new Tika();

    public ParsedDocument parsePdf(InputStream input, String fileName) {
        return parse(input, fileName, "pdf");
    }

    public ParsedDocument parseTxt(InputStream input, String fileName) {
        return parse(input, fileName, "txt");
    }

    public ParsedDocument parseDocx(InputStream input, String fileName) {
        return parse(input, fileName, "docx");
    }

    public ParsedDocument parseXlsx(InputStream input, String fileName) {
        return parse(input, fileName, "xlsx");
    }

    public ParsedDocument parseCsv(InputStream input, String fileName) {
        return parse(input, fileName, "csv");
    }

    public ParsedDocument parseByExtension(InputStream input, String fileName) {
        int dot = fileName.lastIndexOf('.');
        String ext = dot >= 0 ? fileName.substring(dot + 1).toLowerCase() : "txt";
        return parse(input, fileName, ext);
    }

    private ParsedDocument parse(InputStream input, String fileName, String extension) {
        try {
            String content = tika.parseToString(input);
            if (content == null || content.trim().isEmpty()) {
                return new ParsedDocument(fileName, extension, "FAIL", "No se pudo extraer texto (posible PDF escaneado o archivo vacío)");
            }
            return new ParsedDocument(fileName, extension, "OK", content);
        } catch (TikaException | RuntimeException | java.io.IOException e) {
            return new ParsedDocument(fileName, extension, "FAIL", "Error al procesar archivo: " + e.getMessage());
        }
    }

    public static class ParsedDocument {
        public final String fileName;
        public final String extension;
        public final String status;
        public final String normalizedContent;

        public ParsedDocument(String fileName, String extension, String status, String normalizedContent) {
            this.fileName = fileName;
            this.extension = extension;
            this.status = status;
            this.normalizedContent = normalizedContent;
        }
    }
}
