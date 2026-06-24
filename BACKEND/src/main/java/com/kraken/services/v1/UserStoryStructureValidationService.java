package com.kraken.services.v1;

import com.kraken.dto.responses.v1.UserStoryStructureValidationResponseDTO;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class UserStoryStructureValidationService {

    private static final Pattern HU_STANDARD_PATTERN = Pattern.compile(
            "(?is)\\bcomo\\b\\s+(.+?)\\s*,?\\s*\\bquiero\\b\\s+(.+?)\\s*,?\\s*\\bpara\\b\\s+(.+?)(?:[\\r\\n\\.]|$)");
    private static final Pattern ESCENARIO_PATTERN = Pattern.compile("(?im)^\\s*escenario\\s*:");
    private static final Pattern CRITERIO_HEADING_PATTERN = Pattern.compile("(?i)criterios?\\s+de\\s+aceptaci[oó]n");

    public UserStoryStructureValidationResponseDTO validate(MultipartFile file, String userInput) {
        String text = resolveInputText(file, userInput);
        String normalized = normalize(text);

        List<String> missingFields = new ArrayList<>();
        Set<String> detectedKeywords = new LinkedHashSet<>();

        boolean hasComo = hasWord(normalized, "como");
        boolean hasCuando = hasWord(normalized, "cuando");
        boolean hasQuiero = hasWord(normalized, "quiero");
        boolean hasPara = hasWord(normalized, "para");

        collectKeyword(hasComo, "como", detectedKeywords, missingFields);
        collectKeyword(hasCuando, "cuando", detectedKeywords, missingFields);
        collectKeyword(hasQuiero, "quiero", detectedKeywords, missingFields);
        collectKeyword(hasPara, "para", detectedKeywords, missingFields);

        Matcher matcher = HU_STANDARD_PATTERN.matcher(normalized);
        boolean standardFormat = matcher.find();

        String role = standardFormat ? safeGroup(matcher, 1) : null;
        String need = standardFormat ? safeGroup(matcher, 2) : null;
        String benefit = standardFormat ? safeGroup(matcher, 3) : null;

        if (!standardFormat) {
            missingFields.add("formato estandar: Como [rol], quiero [necesidad], para [beneficio]");
        }

        if (role == null || role.isBlank()) {
            missingFields.add("rol (en 'Como')");
        }
        if (need == null || need.isBlank()) {
            missingFields.add("necesidad o funcionalidad (en 'Quiero')");
        }
        if (benefit == null || benefit.isBlank()) {
            missingFields.add("beneficio o valor esperado (en 'Para')");
        }

        int acceptanceCriteriaCount = countAcceptanceCriteria(normalized);
        boolean hasAcceptanceCriteria = acceptanceCriteriaCount > 0;

        boolean hasStructure = missingFields.isEmpty();
        boolean readyForRefinement = hasStructure && hasAcceptanceCriteria;

        String message;
        int code;
        boolean success;

        if (!hasStructure) {
            message = "Ingresa la informacion faltante: " + String.join(", ", deduplicate(missingFields));
            code = HttpStatus.BAD_REQUEST.value();
            success = false;
        } else if (!hasAcceptanceCriteria) {
            message = "La HU ingresada no tiene criterios de aceptacion asociados";
            code = HttpStatus.UNPROCESSABLE_ENTITY.value();
            success = false;
        } else {
            message = "Estructura validada y exitosa. La HU ingresada se encuentra lista para refinamiento";
            code = HttpStatus.OK.value();
            success = true;
        }

        return UserStoryStructureValidationResponseDTO.builder()
                .success(success)
                .code(code)
                .message(message)
                .standardFormat(standardFormat)
                .hasAcceptanceCriteria(hasAcceptanceCriteria)
                .acceptanceCriteriaCount(acceptanceCriteriaCount)
                .readyForRefinement(readyForRefinement)
                .missingFields(deduplicate(missingFields))
                .detectedKeywords(new ArrayList<>(detectedKeywords))
                .extractedRole(role)
                .extractedNeed(need)
                .extractedBenefit(benefit)
                .build();
    }

    private String resolveInputText(MultipartFile file, String userInput) {
        boolean hasFile = file != null && !file.isEmpty();
        boolean hasText = userInput != null && !userInput.trim().isEmpty();

        if (!hasFile && !hasText) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Debes enviar una HU en archivo (txt, pdf, doc, docx) o en texto.");
        }

        if (hasText) {
            return userInput;
        }

        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);

        try {
            if (filename.endsWith(".txt")) {
                return new String(file.getBytes(), StandardCharsets.UTF_8);
            }
            if (filename.endsWith(".pdf")) {
                try (PDDocument doc = PDDocument.load(file.getBytes())) {
                    return new PDFTextStripper().getText(doc);
                }
            }
            if (filename.endsWith(".docx")) {
                try (XWPFDocument doc = new XWPFDocument(new ByteArrayInputStream(file.getBytes()));
                     XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
                    return extractor.getText();
                }
            }
            if (filename.endsWith(".doc")) {
                try (HWPFDocument doc = new HWPFDocument(new ByteArrayInputStream(file.getBytes()));
                     WordExtractor extractor = new WordExtractor(doc)) {
                    return extractor.getText();
                }
            }
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No fue posible leer el archivo de HU. Verifica formato y contenido.", ex);
        }

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Formato no soportado. Solo se permiten archivos txt, pdf, doc y docx.");
    }

    private String normalize(String input) {
        if (input == null) {
            return "";
        }
        String ascii = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return ascii.replace('\u0000', ' ').trim();
    }

    private boolean hasWord(String input, String word) {
        return Pattern.compile("(?i)\\b" + Pattern.quote(word) + "\\b").matcher(input).find();
    }

    private void collectKeyword(boolean found, String keyword, Set<String> detectedKeywords, List<String> missingFields) {
        if (found) {
            detectedKeywords.add(keyword);
        } else {
            missingFields.add("palabra clave '" + keyword + "'");
        }
    }

    private int countAcceptanceCriteria(String normalizedText) {
        int escenarios = countMatches(ESCENARIO_PATTERN, normalizedText);
        int criteriosHeading = countMatches(CRITERIO_HEADING_PATTERN, normalizedText);
        return Math.max(escenarios, criteriosHeading);
    }

    private int countMatches(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private String safeGroup(Matcher matcher, int group) {
        String value = matcher.group(group);
        if (value == null) {
            return null;
        }
        return value.trim();
    }

    private List<String> deduplicate(List<String> values) {
        return new ArrayList<>(new LinkedHashSet<>(values));
    }
}
