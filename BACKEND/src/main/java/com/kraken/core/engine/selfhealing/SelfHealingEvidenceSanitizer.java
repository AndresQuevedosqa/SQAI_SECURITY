package com.kraken.core.engine.selfhealing;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class SelfHealingEvidenceSanitizer {

    private static final Pattern KEY_VALUE_SENSITIVE_PATTERN = Pattern.compile(
            "(?i)(password|passwd|pwd|secret|token|access[_-]?token|refresh[_-]?token|api[_-]?key|apikey|client[_-]?secret|authorization|bearer|session[_-]?id|cookie)(\\s*[:=]\\s*)([^\\s,;\\\"']+)");
    private static final Pattern URL_QUERY_SENSITIVE_PATTERN = Pattern.compile(
            "(?i)(password|passwd|pwd|secret|token|access[_-]?token|refresh[_-]?token|api[_-]?key|apikey|client[_-]?secret|session[_-]?id)=([^&#\\s]+)");
    private static final Pattern BASIC_AUTH_URL_PATTERN = Pattern.compile(
            "(?i)(https?://[^:/@\\s]+:)([^@/\\s]+)(@)");
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "(?i)\\b([A-Z0-9._%+-]{1,64})@([A-Z0-9.-]+\\.[A-Z]{2,})\\b");
    private static final Pattern JWT_PATTERN = Pattern.compile(
            "\\b([A-Za-z0-9_-]{10,})\\.([A-Za-z0-9_-]{10,})\\.([A-Za-z0-9_-]{10,})\\b");

    public String sanitizeLocator(String locator) {
        return sanitizeText(locator);
    }

    public String sanitizeText(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return rawText;
        }

        String sanitized = rawText;
        sanitized = sanitizeKeyValueSegments(sanitized);
        sanitized = sanitizeUrlQuerySegments(sanitized);
        sanitized = sanitizeBasicAuthUrl(sanitized);
        sanitized = sanitizeEmails(sanitized);
        sanitized = sanitizeJwtTokens(sanitized);
        return sanitized;
    }

    private String sanitizeKeyValueSegments(String input) {
        Matcher matcher = KEY_VALUE_SENSITIVE_PATTERN.matcher(input);
        StringBuffer output = new StringBuffer();
        while (matcher.find()) {
            String replacement = matcher.group(1) + matcher.group(2) + maskValue(matcher.group(3));
            matcher.appendReplacement(output, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(output);
        return output.toString();
    }

    private String sanitizeUrlQuerySegments(String input) {
        Matcher matcher = URL_QUERY_SENSITIVE_PATTERN.matcher(input);
        StringBuffer output = new StringBuffer();
        while (matcher.find()) {
            String replacement = matcher.group(1) + "=" + maskValue(matcher.group(2));
            matcher.appendReplacement(output, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(output);
        return output.toString();
    }

    private String sanitizeBasicAuthUrl(String input) {
        Matcher matcher = BASIC_AUTH_URL_PATTERN.matcher(input);
        StringBuffer output = new StringBuffer();
        while (matcher.find()) {
            String replacement = matcher.group(1) + maskValue(matcher.group(2)) + matcher.group(3);
            matcher.appendReplacement(output, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(output);
        return output.toString();
    }

    private String sanitizeEmails(String input) {
        Matcher matcher = EMAIL_PATTERN.matcher(input);
        StringBuffer output = new StringBuffer();
        while (matcher.find()) {
            String replacement = maskEmail(matcher.group(1), matcher.group(2));
            matcher.appendReplacement(output, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(output);
        return output.toString();
    }

    private String sanitizeJwtTokens(String input) {
        Matcher matcher = JWT_PATTERN.matcher(input);
        StringBuffer output = new StringBuffer();
        while (matcher.find()) {
            String replacement = maskJwt(matcher.group(0));
            matcher.appendReplacement(output, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(output);
        return output.toString();
    }

    private String maskValue(String value) {
        if (value == null) {
            return null;
        }

        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return trimmed;
        }
        if (trimmed.length() <= 4) {
            return "*".repeat(trimmed.length());
        }
        if (trimmed.length() <= 8) {
            return trimmed.substring(0, 1) + "***" + trimmed.substring(trimmed.length() - 1);
        }
        return trimmed.substring(0, 2) + "***" + trimmed.substring(trimmed.length() - 2);
    }

    private String maskEmail(String localPart, String domain) {
        String normalizedLocal = localPart == null ? "" : localPart;
        String normalizedDomain = domain == null ? "" : domain.toLowerCase(Locale.ROOT);
        if (normalizedLocal.length() <= 2) {
            return "**@" + normalizedDomain;
        }
        return normalizedLocal.substring(0, 1) + "***" + normalizedLocal.substring(normalizedLocal.length() - 1)
                + "@" + normalizedDomain;
    }

    private String maskJwt(String token) {
        if (token == null || token.length() < 12) {
            return "***";
        }
        return token.substring(0, 6) + "***" + token.substring(token.length() - 6);
    }
}