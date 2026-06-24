package com.kraken.core.engine.selfhealing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class SelfHealingLocatorApplyService {

    private static final Logger logger = LoggerFactory.getLogger(SelfHealingLocatorApplyService.class);
    private static final String FEATURES_FOLDER = "/app/features";

    // 1b) Score minimo para AUTO-APLICAR (reescribir el .feature) un heal. Runtime usa
    //     MIN_CONFIDENCE_SCORE (=60); aqui exigimos alta confianza para PERSISTIR y no
    //     corromper localizadores buenos. Configurable: env SELFHEALING_APPLY_MIN_SCORE.
    @Value("${selfhealing.apply.min-score:85}")
    private int applyMinScore;

    private final SelfHealingLocatorStagingService stagingService;

    public SelfHealingLocatorApplyService(SelfHealingLocatorStagingService stagingService) {
        this.stagingService = stagingService;
    }

    public boolean applyStagedLocators(String executionId) {
        List<StagedHealedLocator> stagedLocators = stagingService.getStaged(executionId);
        if (stagedLocators.isEmpty()) {
            return false;
        }

        String testAutomationName = stagedLocators.get(0).getTestAutomationName();
        Path featurePath = resolveFeaturePath(testAutomationName);
        if (!Files.exists(featurePath)) {
            logger.warn("Feature file not found for staged self-healing apply: {}", featurePath);
            return false;
        }

        try {
            String content = Files.readString(featurePath);
            String updatedContent = content;

            int applied = 0;
            for (StagedHealedLocator staged : stagedLocators) {
                // 1b) Solo PERSISTIR heals de alta confianza; los de confianza media (60..84)
                //     se usan en runtime pero NO reescriben el feature (quedan para validacion manual).
                Integer sc = staged.getScoreConfianza();
                if (sc == null || sc < applyMinScore) {
                    logger.info("Self-healing: NO auto-aplica heal de baja confianza (score={}, min={}) para '{}' -> queda para validacion manual",
                            sc, applyMinScore, staged.getOriginalLocator());
                    continue;
                }

                String originalValue = extractOriginalLocatorValue(staged.getOriginalLocator());
                String healedValue = resolveReplacementLocatorValue(staged, originalValue);

                if (isBlank(originalValue) || isBlank(healedValue) || originalValue.equals(healedValue)) {
                    continue;
                }

                updatedContent = updatedContent.replaceFirst(
                        Pattern.quote(originalValue),
                        Matcher.quoteReplacement(healedValue));
                applied++;
            }

            if (!content.equals(updatedContent)) {
                Files.writeString(featurePath, updatedContent);
                logger.info("Applied {} staged self-healed locators (score>={}) to {}", applied, applyMinScore, featurePath);
            }

            stagingService.clear(executionId);
            return true;
        } catch (IOException ex) {
            logger.error("Error applying staged self-healed locators for execution {}", executionId, ex);
            return false;
        }
    }

    private Path resolveFeaturePath(String testAutomationName) {
        String fileName = testAutomationName;
        if (!fileName.endsWith(".feature")) {
            fileName += ".feature";
        }
        return Paths.get(FEATURES_FOLDER, fileName);
    }

    private String extractOriginalLocatorValue(String originalLocator) {
        if (isBlank(originalLocator)) {
            return null;
        }

        String raw = originalLocator.trim();
        int idx = raw.indexOf(':');
        if (idx < 0 || idx >= raw.length() - 1) {
            return raw;
        }
        return raw.substring(idx + 1).trim();
    }

    private String resolveReplacementLocatorValue(StagedHealedLocator staged, String originalValue) {
        if (staged == null || isBlank(originalValue)) {
            return staged == null ? null : staged.getHealedLocatorValue();
        }

        String originalType = extractOriginalLocatorType(staged.getOriginalLocator());
        String healedType = normalizeLocatorType(staged.getHealedLocatorType());
        String healedValue = staged.getHealedLocatorValue();

        if ("xpath".equals(originalType) && !isBlank(healedValue)) {
            if ("id".equals(healedType)) {
                String rewritten = replaceXpathAttributeValue(originalValue, "id", healedValue);
                if (!rewritten.equals(originalValue)) {
                    return rewritten;
                }
            }

            if ("name".equals(healedType)) {
                String rewritten = replaceXpathAttributeValue(originalValue, "name", healedValue);
                if (!rewritten.equals(originalValue)) {
                    return rewritten;
                }
            }
        }

        return healedValue;
    }

    private String extractOriginalLocatorType(String originalLocator) {
        if (isBlank(originalLocator)) {
            return null;
        }

        String raw = originalLocator.trim();
        int idx = raw.indexOf(':');
        if (idx <= 0) {
            return null;
        }

        String prefix = raw.substring(0, idx).trim().toLowerCase(Locale.ROOT);
        if (prefix.startsWith("by.")) {
            prefix = prefix.substring(3);
        }
        if ("cssselector".equals(prefix)) {
            return "css";
        }
        return prefix;
    }

    private String normalizeLocatorType(String locatorType) {
        if (isBlank(locatorType)) {
            return null;
        }

        String normalized = locatorType.trim().toLowerCase(Locale.ROOT);
        if ("css selector".equals(normalized)) {
            return "css";
        }
        return normalized;
    }

    private String replaceXpathAttributeValue(String xpath, String attribute, String newValue) {
        if (isBlank(xpath) || isBlank(attribute) || isBlank(newValue)) {
            return xpath;
        }

        Pattern pattern = Pattern.compile("(@" + Pattern.quote(attribute) + "\\s*=\\s*)(['\"])([^'\"]*)(['\"])", Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(xpath);
        if (!matcher.find()) {
            return xpath;
        }

        String prefix = matcher.group(1);
        String quote = matcher.group(2);
        String replacement = prefix + quote + newValue + quote;
        return matcher.replaceFirst(Matcher.quoteReplacement(replacement));
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().toLowerCase(Locale.ROOT).isEmpty();
    }
}
