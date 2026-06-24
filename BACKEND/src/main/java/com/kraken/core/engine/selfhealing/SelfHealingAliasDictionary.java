package com.kraken.core.engine.selfhealing;

import com.kraken.config.AppConfig;

import java.text.Normalizer;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class SelfHealingAliasDictionary {

    private static final String PREFIX = "selfhealing.alias-groups.";
    private static final Map<String, Set<String>> DEFAULT_GROUPS = Map.of(
            "password", Set.of("password", "contrasena", "clave", "pass", "passwd", "secret", "pin"),
            "email", Set.of("email", "correo", "mail", "usuario", "user", "login"),
            "submit", Set.of("submit", "signin", "entrar", "ingresar", "acceder", "continuar"));

    private static final Map<String, Set<String>> ALIAS_GROUPS = loadAliasGroups();

    private SelfHealingAliasDictionary() {
    }

    public static Map<String, Set<String>> getAliasGroups() {
        return ALIAS_GROUPS;
    }

    public static Collection<Set<String>> getGroups() {
        return ALIAS_GROUPS.values();
    }

    public static boolean matchesGroup(Set<String> tokens, String groupName) {
        if (tokens == null || tokens.isEmpty() || groupName == null || groupName.isBlank()) {
            return false;
        }
        return matchesAliases(tokens, ALIAS_GROUPS.getOrDefault(normalize(groupName), Collections.emptySet()));
    }

    private static Map<String, Set<String>> loadAliasGroups() {
        Map<String, Set<String>> groups = new LinkedHashMap<>();
        DEFAULT_GROUPS.forEach((key, value) -> groups.put(key, new LinkedHashSet<>(value)));

        Map<String, String> configuredGroups = AppConfig.getByPrefix(PREFIX);
        for (Map.Entry<String, String> entry : configuredGroups.entrySet()) {
            String rawKey = entry.getKey();
            String groupName = normalize(rawKey.substring(PREFIX.length()));
            Set<String> aliases = parseAliases(entry.getValue());
            if (!groupName.isBlank() && !aliases.isEmpty()) {
                groups.put(groupName, aliases);
            }
        }

        Map<String, Set<String>> immutableGroups = new LinkedHashMap<>();
        groups.forEach((key, value) -> immutableGroups.put(key, Collections.unmodifiableSet(new LinkedHashSet<>(value))));
        return Collections.unmodifiableMap(immutableGroups);
    }

    private static Set<String> parseAliases(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return Collections.emptySet();
        }

        Set<String> aliases = new LinkedHashSet<>();
        for (String item : rawValue.split(",")) {
            String normalized = normalize(item);
            if (!normalized.isBlank()) {
                aliases.add(normalized);
            }
        }
        return aliases;
    }

    private static boolean matchesAliases(Set<String> tokens, Set<String> aliases) {
        if (tokens == null || tokens.isEmpty() || aliases == null || aliases.isEmpty()) {
            return false;
        }

        for (String token : tokens) {
            String normalizedToken = normalize(token);
            if (normalizedToken.isBlank()) {
                continue;
            }
            for (String alias : aliases) {
                if (matchesAlias(normalizedToken, alias)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matchesAlias(String token, String alias) {
        if (token.equals(alias)) {
            return true;
        }
        if (token.length() >= 4 && token.contains(alias)) {
            return true;
        }
        return alias.length() >= 4 && alias.contains(token);
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }
}
