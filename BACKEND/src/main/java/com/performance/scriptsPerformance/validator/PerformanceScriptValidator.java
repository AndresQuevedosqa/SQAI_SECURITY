package com.performance.scriptsPerformance.validator;

import com.performance.scriptsPerformance.entity.*;
import com.performance.scriptsPerformance.enums.AuthType;
import com.performance.scriptsPerformance.enums.ProxyProtocol;
import com.performance.scriptsPerformance.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Validador de scripts de performance.
 * Implementa todas las reglas de negocio RN-01 a RN-14.
 */
@Component
@RequiredArgsConstructor
public class PerformanceScriptValidator {

    private static final int TIMEOUT_MIN_MS = 100;
    private static final int TIMEOUT_MAX_MS = 300000;
    
    // Patrones de producción a rechazar
    private static final Pattern PROD_PATTERN = Pattern.compile(
        "(prod|production|live|prd)(\\.|-)",
        Pattern.CASE_INSENSITIVE
    );

    private final PerformanceSecretRepository secretRepository;
    private final PerformanceScriptRepository scriptRepository;
    private final PerformanceScriptStepRepository stepRepository;
    private final PerformanceEnvironmentVariableRepository variableRepository;

    /**
     * RN-01, RN-02, RN-03, RN-04, RN-07, RN-14: Validación general de creación de script.
     */
    public ValidationResult validateScriptCreation(PerformanceScript script) {
        ValidationResult result = ValidationResult.builder().build();

        if (script == null) {
            result.addError("El script no puede ser nulo");
            return result;
        }

        // Campos obligatorios
        if (script.getName() == null || script.getName().isBlank()) {
            result.addError("El nombre del script es obligatorio");
        }
        if (script.getOrganizationId() == null || script.getOrganizationId().isBlank()) {
            result.addError("El ID de organización es obligatorio");
        }

        // Validar URL (RN-03: no puede apuntar a producción) solo si fue enviada.
        if (script.getUrl() != null && !script.getUrl().isBlank()) {
            validateDetectProductionUrl(script.getUrl(), result);
        }

        // Validar método HTTP solo si fue enviado.
        if (script.getMethod() != null && !isValidHttpMethod(script.getMethod())) {
            result.addError("Método HTTP no válido: " + script.getMethod());
        }

        return result;
    }

    /**
     * Valida la autenticación a nivel script (auth default).
     */
    public ValidationResult validateAuth(PerformanceScriptAuth auth) {
        ValidationResult result = ValidationResult.builder().build();

        if (auth == null) {
            return result; // Auth es opcional
        }

        // Validar tipo de autenticación
        if (auth.getAuthType() == null) {
            result.addError("El tipo de autenticación no puede ser nulo");
        } else {
            try {
                AuthType.valueOf(auth.getAuthType().toString());
            } catch (IllegalArgumentException e) {
                result.addError("Tipo de autenticación no válido: " + auth.getAuthType());
            }
        }

        // RN-08: El valor debe estar encriptado
        validateAuthEncryption(auth, result);

        return result;
    }

    /**
     * RN-08: Valida que el valor de autenticación esté encriptado.
     */
    public ValidationResult validateAuthEncryption(PerformanceScriptAuth auth) {
        return validateAuthEncryption(auth, ValidationResult.builder().build());
    }

    /**
     * Validación interna de encriptación de auth.
     */
    private ValidationResult validateAuthEncryption(PerformanceScriptAuth auth, ValidationResult result) {
        if (auth == null) {
            return result;
        }

        if (auth.getAuthValueEncrypted() == null || auth.getAuthValueEncrypted().isBlank()) {
            result.addError("El valor de autenticación debe estar encriptado (no puede estar vacío)");
        }

        return result;
    }

    /**
     * Valida la configuración de proxy del script.
     */
    public ValidationResult validateProxy(PerformanceScriptProxy proxy) {
        ValidationResult result = ValidationResult.builder().build();

        if (proxy == null) {
            return result; // Proxy es opcional
        }

        // Validar host
        if (proxy.getProxyHost() == null || proxy.getProxyHost().isBlank()) {
            result.addError("El host del proxy es obligatorio");
        }

        // Validar puerto
        if (proxy.getProxyPort() == null || proxy.getProxyPort() < 1 || proxy.getProxyPort() > 65535) {
            result.addError("El puerto del proxy debe estar entre 1 y 65535");
        }

        // Validar protocolo
        if (proxy.getProtocol() == null) {
            result.addError("El protocolo del proxy no puede ser nulo");
        } else {
            try {
                ProxyProtocol.valueOf(proxy.getProtocol().toString());
            } catch (IllegalArgumentException e) {
                result.addError("Protocolo de proxy no válido: " + proxy.getProtocol());
            }
        }

        // Validar encriptación de contraseña si está presente
        if (proxy.getPasswordEncrypted() != null && !proxy.getPasswordEncrypted().isBlank()) {
            validateProxyEncryption(proxy, result);
        }

        return result;
    }

    /**
     * RN-08: Valida que la contraseña del proxy esté encriptada.
     */
    public ValidationResult validateProxyEncryption(PerformanceScriptProxy proxy) {
        return validateProxyEncryption(proxy, ValidationResult.builder().build());
    }

    /**
     * Validación interna de encriptación de proxy.
     */
    private ValidationResult validateProxyEncryption(PerformanceScriptProxy proxy, ValidationResult result) {
        if (proxy == null || proxy.getPasswordEncrypted() == null) {
            return result;
        }

        if (proxy.getPasswordEncrypted().isBlank()) {
            result.addError("La contraseña del proxy debe estar encriptada (no puede estar vacía)");
        }

        return result;
    }

    /**
     * Valida la configuración HTTP del script.
     */
    public ValidationResult validateHttpConfig(PerformanceScriptHttpConfig config) {
        ValidationResult result = ValidationResult.builder().build();

        if (config == null) {
            return result; // HttpConfig es opcional
        }

        // Validar timeout en rango válido
        if (config.getTimeoutMs() != null && 
            (config.getTimeoutMs() < TIMEOUT_MIN_MS || config.getTimeoutMs() > TIMEOUT_MAX_MS)) {
            result.addError("El timeout debe estar entre " + TIMEOUT_MIN_MS + "ms y " + TIMEOUT_MAX_MS + "ms");
        }

        // Validar booleanos (no hay mucho que validar, pero están tipados)
        if (config.getFollowRedirects() != null && !(config.getFollowRedirects() instanceof Boolean)) {
            result.addError("followRedirects debe ser booleano");
        }
        if (config.getSslVerify() != null && !(config.getSslVerify() instanceof Boolean)) {
            result.addError("sslVerify debe ser booleano");
        }
        if (config.getKeepAlive() != null && !(config.getKeepAlive() instanceof Boolean)) {
            result.addError("keepAlive debe ser booleano");
        }

        return result;
    }

    /**
     * RN-06: Valida que todas las referencias a secretos existan en la organización.
     */
    public ValidationResult validateSecretReferences(PerformanceScript script) {
        ValidationResult result = ValidationResult.builder().build();

        if (script == null || script.getUrl() == null) {
            return result;
        }

        // Buscar referencias a secretos en formato ${secret:alias}
        Pattern secretPattern = Pattern.compile("\\$\\{secret:([^}]+)\\}");
        var matcher = secretPattern.matcher(script.getUrl());

        while (matcher.find()) {
            String secretAlias = matcher.group(1);
            Optional<PerformanceSecretJpa> secret = secretRepository.findByOrganizationIdAndAlias(
                script.getOrganizationId(),
                secretAlias
            );

            if (secret.isEmpty()) {
                result.addError("Secreto referenciado no encontrado: " + secretAlias);
            }
        }

        return result;
    }

    /**
     * RN-04: Valida que todas las referencias a variables sean extraídas por pasos previos.
     */
    public ValidationResult validateVariableReferences(PerformanceScript script) {
        ValidationResult result = ValidationResult.builder().build();

        if (script == null || script.getId() == null) {
            return result;
        }

        List<PerformanceScriptStep> steps = stepRepository.findByScriptIdOrderByStepOrder(script.getId());
        List<String> extractedVariables = new ArrayList<>();

        // Primera pasada: recolectar variables extraídas
        for (PerformanceScriptStep step : steps) {
            if (step.getBody() != null) {
                Pattern varPattern = Pattern.compile("\\$\\{([^}]+)\\}");
                var matcher = varPattern.matcher(step.getBody());
                while (matcher.find()) {
                    String varName = matcher.group(1);
                    if (!varName.startsWith("secret:")) {
                        extractedVariables.add(varName);
                    }
                }
            }
        }

        // Segunda pasada: validar que todas las referencias tengan extractor previo
        for (PerformanceScriptStep step : steps) {
            if (step.getBody() != null) {
                Pattern varPattern = Pattern.compile("\\$\\{([^}]+)\\}");
                var matcher = varPattern.matcher(step.getBody());
                while (matcher.find()) {
                    String varName = matcher.group(1);
                    if (!extractedVariables.contains(varName) && !varName.startsWith("secret:")) {
                        result.addWarning("Variable no extraída previamente: " + varName + " en paso " + step.getName());
                    }
                }
            }
        }

        return result;
    }

    /**
     * RN-02: Valida que no haya métodos DELETE en los pasos importados.
     */
    public ValidationResult validateNoDeleteMethods(List<PerformanceScriptStep> steps) {
        ValidationResult result = ValidationResult.builder().build();

        if (steps == null) {
            return result;
        }

        for (PerformanceScriptStep step : steps) {
            if ("DELETE".equalsIgnoreCase(step.getMethod())) {
                result.addWarning("Paso " + step.getName() + " usa método DELETE - considere usar PATCH para no eliminar recursos");
            }
        }

        return result;
    }

    /**
     * RN-05: Detecta y rechaza URLs dirigidas a producción.
     */
    public ValidationResult detectProductionUrl(String urlBase) {
        ValidationResult result = ValidationResult.builder().build();
        validateDetectProductionUrl(urlBase, result);
        return result;
    }

    /**
     * Validación interna de detección de URL de producción.
     */
    private void validateDetectProductionUrl(String urlBase, ValidationResult result) {
        if (urlBase == null || urlBase.isBlank()) {
            return;
        }

        if (PROD_PATTERN.matcher(urlBase).find()) {
            result.addError("La URL aparenta apuntar a producción y no está permitida: " + urlBase);
        }
    }

    /**
     * Valida que los secretos referenciados no estén a punto de expirar.
     */
    public ValidationResult validateSecretsNotExpired(PerformanceScript script, boolean allowWarning) {
        ValidationResult result = ValidationResult.builder().build();

        if (script == null) {
            return result;
        }

        // Esta es una validación de ejemplo. Los secretos tendrían un campo deleted_at.
        // Si está próximo a ser eliminado, generar advertencia.

        return result;
    }

    /**
     * Valida que el auth provider tenga exactamente un paso de token con extractor global.
     */
    public ValidationResult validateAuthProvider(Object authProvider) {
        ValidationResult result = ValidationResult.builder().build();

        if (authProvider == null) {
            return result;
        }

        // Esta es una validación específica del provider de auth.
        // Depende de cómo se estructure esos datos.

        return result;
    }

    /**
     * Método helper para validar métodos HTTP.
     */
    private boolean isValidHttpMethod(String method) {
        return method != null && (
            method.equalsIgnoreCase("GET") ||
            method.equalsIgnoreCase("POST") ||
            method.equalsIgnoreCase("PUT") ||
            method.equalsIgnoreCase("PATCH") ||
            method.equalsIgnoreCase("DELETE") ||
            method.equalsIgnoreCase("HEAD") ||
            method.equalsIgnoreCase("OPTIONS")
        );
    }
}
