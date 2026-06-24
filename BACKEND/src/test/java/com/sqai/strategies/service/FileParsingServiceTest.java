package com.sqai.strategies.service;

import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import static org.junit.jupiter.api.Assertions.*;

class FileParsingServiceTest {
    FileParsingService service = new FileParsingService();

    @Test
    void testParsePdfWithText() throws Exception {
        try (InputStream in = new ClassPathResource("testfiles/sample-text.pdf").getInputStream()) {
            FileParsingService.ParsedDocument doc = service.parsePdf(in, "sample-text.pdf");
            assertEquals("OK", doc.status);
            assertTrue(doc.normalizedContent.contains("Texto de ejemplo"));
        }
    }

    @Test
    void testParsePdfScanned() throws Exception {
        try (InputStream in = new ClassPathResource("testfiles/sample-scanned.pdf").getInputStream()) {
            FileParsingService.ParsedDocument doc = service.parsePdf(in, "sample-scanned.pdf");
            assertEquals("FAIL", doc.status);
            assertTrue(doc.normalizedContent.contains("No se pudo extraer texto"));
        }
    }


    @Test
    void testParseDocx() throws Exception {
        try (InputStream in = new ClassPathResource("testfiles/sample-table.docx").getInputStream()) {
            FileParsingService.ParsedDocument doc = service.parseDocx(in, "sample-table.docx");
            assertEquals("OK", doc.status);
            // El contenido extraído puede variar, solo validamos que no esté vacío
            assertNotNull(doc.normalizedContent);
            assertFalse(doc.normalizedContent.isBlank());
        }
    }

    @Test
    void testParseTxt() throws Exception {
        try (InputStream in = new ClassPathResource("testfiles/sample.txt").getInputStream()) {
            FileParsingService.ParsedDocument doc = service.parseTxt(in, "sample.txt");
            assertEquals("OK", doc.status);
            assertTrue(doc.normalizedContent.contains("Texto plano de ejemplo"));
        }
    }

    @Test
    void testParseXlsx() throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sheet = wb.createSheet("Casos");
            XSSFRow header = sheet.createRow(0);
            header.createCell(0).setCellValue("Caso de prueba");
            header.createCell(1).setCellValue("Resultado esperado");
            XSSFRow data = sheet.createRow(1);
            data.createCell(0).setCellValue("Login con credenciales validas");
            data.createCell(1).setCellValue("Acceso concedido");
            wb.write(bos);
        }
        try (InputStream in = new ByteArrayInputStream(bos.toByteArray())) {
            FileParsingService.ParsedDocument doc = service.parseXlsx(in, "sample.xlsx");
            assertEquals("OK", doc.status);
            assertFalse(doc.normalizedContent.isBlank());
        }
    }

    @Test
    void testParseCsv() throws Exception {
        try (InputStream in = new ClassPathResource("testfiles/sample.csv").getInputStream()) {
            FileParsingService.ParsedDocument doc = service.parseCsv(in, "sample.csv");
            assertEquals("OK", doc.status);
            assertTrue(doc.normalizedContent.contains("Login con credenciales validas"));
        }
    }
}
