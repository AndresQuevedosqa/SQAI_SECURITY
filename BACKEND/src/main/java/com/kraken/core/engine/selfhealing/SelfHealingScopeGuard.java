package com.kraken.core.engine.selfhealing;

import org.openqa.selenium.By;

import java.util.Locale;
import java.util.Set;

public class SelfHealingScopeGuard {

    private static final Set<String> ALLOWED_LOCATOR_TYPES = Set.of(
            "id",
            "name",
            "css",
            "css selector",
            "xpath",
            "linktext",
            "link text",
            "partiallinktext",
            "partial link text");

    public boolean canHeal(By locator) {
        if (locator == null) {
            return false;
        }

        String raw = locator.toString();
        if (raw == null || raw.isBlank()) {
            return false;
        }

        if (raw.startsWith("By.id:")
                || raw.startsWith("By.name:")
                || raw.startsWith("By.cssSelector:")
                || raw.startsWith("By.xpath:")
                || raw.startsWith("By.linkText:")
                || raw.startsWith("By.partialLinkText:")) {
            return true;
        }

        return false;
    }

    public boolean isAllowedAlternative(String tipo, String valor) {
        if (tipo == null || valor == null) {
            return false;
        }

        String normalizedType = tipo.trim().toLowerCase(Locale.ROOT);
        String normalizedValue = valor.trim();

        if (normalizedValue.isEmpty()) {
            return false;
        }

        if (!ALLOWED_LOCATOR_TYPES.contains(normalizedType)) {
            return false;
        }

        // Self-healing solo puede proponer locators; evita contenido que parezca dato de prueba
        // o texto de aserción embebido como alternativa de reemplazo.
        if (normalizedValue.length() > 512) {
            return false;
        }

        return true;
    }
}
