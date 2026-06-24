package com.performance.scriptsPerformance.validator;

import com.performance.scriptsPerformance.entity.PerformanceScript;
import com.performance.scriptsPerformance.entity.PerformanceScriptAuth;
import com.performance.scriptsPerformance.entity.PerformanceScriptHttpConfig;
import com.performance.scriptsPerformance.entity.PerformanceScriptProxy;
import com.performance.scriptsPerformance.entity.PerformanceScriptStep;
import com.performance.scriptsPerformance.enums.AuthType;
import com.performance.scriptsPerformance.enums.ProxyProtocol;
import com.performance.scriptsPerformance.repository.PerformanceEnvironmentVariableRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepRepository;
import com.performance.scriptsPerformance.repository.PerformanceSecretRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PerformanceScriptValidatorTest {

    private PerformanceSecretRepository secretRepository;
    private PerformanceScriptRepository scriptRepository;
    private PerformanceScriptStepRepository stepRepository;
    private PerformanceEnvironmentVariableRepository variableRepository;

    private PerformanceScriptValidator validator;

    @BeforeEach
    void setUp() {
        secretRepository = mock(PerformanceSecretRepository.class);
        scriptRepository = mock(PerformanceScriptRepository.class);
        stepRepository = mock(PerformanceScriptStepRepository.class);
        variableRepository = mock(PerformanceEnvironmentVariableRepository.class);

        validator = new PerformanceScriptValidator(
            secretRepository,
            scriptRepository,
            stepRepository,
            variableRepository
        );
    }

    @Test
    void should_returnError_whenScriptIsNull_givenValidateScriptCreation() {
        ValidationResult result = validator.validateScriptCreation(null);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("no puede ser nulo")));
    }

    @Test
    void should_returnErrors_whenRequiredFieldsAreMissing_givenValidateScriptCreation() {
        PerformanceScript script = PerformanceScript.builder().build();

        ValidationResult result = validator.validateScriptCreation(script);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("nombre del script")));
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("organización")));
    }

    @Test
    void should_returnValid_whenMethodAndUrlAreMissing_givenValidateScriptCreation() {
        PerformanceScript script = PerformanceScript.builder()
            .name("Script padre")
            .organizationId("org-1")
            .build();

        ValidationResult result = validator.validateScriptCreation(script);

        assertTrue(result.isValid());
        assertTrue(result.getErrors().isEmpty());
    }

    @Test
    void should_returnError_whenMethodIsInvalid_givenValidateScriptCreation() {
        PerformanceScript script = baseScript();
        script.setMethod("TRACE");

        ValidationResult result = validator.validateScriptCreation(script);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("Método HTTP no válido")));
    }

    @Test
    void should_returnError_whenProductionUrlDetected_givenValidateScriptCreation() {
        PerformanceScript script = baseScript();
        script.setUrl("https://api-prod.example.com/users");

        ValidationResult result = validator.validateScriptCreation(script);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("producción")));
    }

    @Test
    void should_returnValid_whenScriptIsCorrect_givenValidateScriptCreation() {
        PerformanceScript script = baseScript();

        ValidationResult result = validator.validateScriptCreation(script);

        assertTrue(result.isValid());
        assertTrue(result.getErrors().isEmpty());
    }

    @Test
    void should_returnValid_whenAuthIsNull_givenValidateAuth() {
        ValidationResult result = validator.validateAuth(null);

        assertTrue(result.isValid());
    }

    @Test
    void should_returnError_whenAuthTypeIsNull_givenValidateAuth() {
        PerformanceScriptAuth auth = PerformanceScriptAuth.builder()
            .authType(null)
            .authValueEncrypted("enc")
            .build();

        ValidationResult result = validator.validateAuth(auth);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("tipo de autenticación")));
    }

    @Test
    void should_returnError_whenEncryptedAuthValueIsEmpty_givenValidateAuth() {
        PerformanceScriptAuth auth = PerformanceScriptAuth.builder()
            .authType(AuthType.BEARER)
            .authValueEncrypted("")
            .build();

        ValidationResult result = validator.validateAuth(auth);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("debe estar encriptado")));
    }

    @Test
    void should_returnError_whenProxyHostAndPortAreInvalid_givenValidateProxy() {
        PerformanceScriptProxy proxy = PerformanceScriptProxy.builder()
            .proxyHost("")
            .proxyPort(70000)
            .protocol(ProxyProtocol.HTTP)
            .build();

        ValidationResult result = validator.validateProxy(proxy);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("host del proxy")));
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("puerto del proxy")));
    }

    @Test
    void should_returnError_whenProxyProtocolIsNull_givenValidateProxy() {
        PerformanceScriptProxy proxy = PerformanceScriptProxy.builder()
            .proxyHost("proxy.local")
            .proxyPort(8080)
            .protocol(null)
            .build();

        ValidationResult result = validator.validateProxy(proxy);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("protocolo del proxy")));
    }

    @Test
    void should_returnError_whenProxyPasswordEncryptedIsBlank_givenValidateProxyEncryption() {
        PerformanceScriptProxy proxy = PerformanceScriptProxy.builder()
            .passwordEncrypted(" ")
            .build();

        ValidationResult result = validator.validateProxyEncryption(proxy);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("contraseña del proxy")));
    }

    @Test
    void should_returnError_whenHttpTimeoutOutOfRange_givenValidateHttpConfig() {
        PerformanceScriptHttpConfig config = PerformanceScriptHttpConfig.builder()
            .timeoutMs(50)
            .followRedirects(Boolean.TRUE)
            .keepAlive(Boolean.TRUE)
            .sslVerify(Boolean.TRUE)
            .build();

        ValidationResult result = validator.validateHttpConfig(config);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("timeout")));
    }

    @Test
    void should_returnValid_whenHttpConfigIsInRange_givenValidateHttpConfig() {
        PerformanceScriptHttpConfig config = PerformanceScriptHttpConfig.builder()
            .timeoutMs(1000)
            .followRedirects(Boolean.TRUE)
            .keepAlive(Boolean.FALSE)
            .sslVerify(Boolean.TRUE)
            .build();

        ValidationResult result = validator.validateHttpConfig(config);

        assertTrue(result.isValid());
    }

    @Test
    void should_returnError_whenSecretReferenceDoesNotExist_givenValidateSecretReferences() {
        PerformanceScript script = baseScript();
        script.setUrl("https://staging.example.com/${secret:jwtToken}/health");

        when(secretRepository.findByOrganizationIdAndAlias("org-1", "jwtToken")).thenReturn(Optional.empty());

        ValidationResult result = validator.validateSecretReferences(script);

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("Secreto referenciado no encontrado")));
    }

    @Test
    void should_returnValid_whenSecretReferenceExists_givenValidateSecretReferences() {
        PerformanceScript script = baseScript();
        script.setUrl("https://staging.example.com/${secret:jwtToken}/health");

        when(secretRepository.findByOrganizationIdAndAlias("org-1", "jwtToken"))
            .thenReturn(Optional.of(com.performance.scriptsPerformance.entity.PerformanceSecretJpa.builder()
                .id("s1")
                .organizationId("org-1")
                .alias("jwtToken")
                .secretValueEncrypted("enc")
                .secretType("TOKEN")
                .isActive(true)
                .build()));

        ValidationResult result = validator.validateSecretReferences(script);

        assertTrue(result.isValid());
    }

    @Test
    void should_returnWarning_whenDeleteMethodFound_givenValidateNoDeleteMethods() {
        PerformanceScriptStep step = PerformanceScriptStep.builder()
            .name("Delete user")
            .method("DELETE")
            .build();

        ValidationResult result = validator.validateNoDeleteMethods(List.of(step));

        assertTrue(result.isValid());
        assertTrue(result.hasWarnings());
        assertTrue(result.getWarnings().stream().anyMatch(w -> w.contains("DELETE")));
    }

    @Test
    void should_returnValid_whenNoDeleteMethods_givenValidateNoDeleteMethods() {
        PerformanceScriptStep step = PerformanceScriptStep.builder()
            .name("Get users")
            .method("GET")
            .build();

        ValidationResult result = validator.validateNoDeleteMethods(List.of(step));

        assertTrue(result.isValid());
        assertFalse(result.hasWarnings());
    }

    @Test
    void should_returnNoWarnings_whenVariableReferencesArePresent_givenValidateVariableReferences() {
        PerformanceScript script = baseScript();
        script.setId("script-1");

        PerformanceScriptStep step = PerformanceScriptStep.builder()
            .stepOrder(1)
            .name("Step A")
            .body("{\"token\":\"${authToken}\"}")
            .build();

        when(stepRepository.findByScriptIdOrderByStepOrder("script-1")).thenReturn(List.of(step));

        ValidationResult result = validator.validateVariableReferences(script);

        assertTrue(result.isValid());
    }

    @Test
    void should_returnValid_whenDetectProductionUrlIsNullOrBlank_givenDetectProductionUrl() {
        ValidationResult resultNull = validator.detectProductionUrl(null);
        ValidationResult resultBlank = validator.detectProductionUrl(" ");

        assertTrue(resultNull.isValid());
        assertTrue(resultBlank.isValid());
    }

    @Test
    void should_returnError_whenDetectProductionUrlMatchesProd_givenDetectProductionUrl() {
        ValidationResult result = validator.detectProductionUrl("https://service-production.example.com");

        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("producción")));
    }

    @Test
    void should_returnValid_whenValidateSecretsNotExpired_givenCurrentImplementation() {
        ValidationResult result = validator.validateSecretsNotExpired(baseScript(), true);

        assertTrue(result.isValid());
    }

    @Test
    void should_returnValid_whenValidateAuthProviderNull_givenValidateAuthProvider() {
        ValidationResult result = validator.validateAuthProvider(null);

        assertTrue(result.isValid());
    }

    private PerformanceScript baseScript() {
        return PerformanceScript.builder()
            .id("script-1")
            .organizationId("org-1")
            .name("Smoke")
            .method("GET")
            .url("https://staging.example.com/health")
            .build();
    }
}
