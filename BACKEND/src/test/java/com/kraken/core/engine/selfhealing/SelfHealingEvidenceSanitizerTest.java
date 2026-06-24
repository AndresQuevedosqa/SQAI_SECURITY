package com.kraken.core.engine.selfhealing;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TST-U-06 — Sanitización de datos sensibles en eventos/logs
 *
 * Cubre BE-17:
 *   - Enmascarado de key=value / key:value sensibles (password, token, secret, …)
 *   - Enmascarado de query-params sensibles en URLs
 *   - Enmascarado de credenciales en URLs de Basic Auth
 *   - Enmascarado de direcciones de email
 *   - Enmascarado de JWT tokens
 *   - Contenido no sensible pasa sin modificación
 *   - Entradas nulas/blank se devuelven tal cual
 *   - maskValue(): reglas de longitud (≤4, 5-8, ≥9)
 *   - maskEmail(): locales cortos (≤2) y normales
 *   - Combinación de varios patrones en un mismo texto
 *
 * Traza: BDD-13; RN-23; SEC-04, SEC-05, SEC-06
 */
@DisplayName("TST-U-06 — Sanitización de datos sensibles en eventos/logs")
class SelfHealingEvidenceSanitizerTest {

    private SelfHealingEvidenceSanitizer sanitizer;

    @BeforeEach
    void setUp() {
        sanitizer = new SelfHealingEvidenceSanitizer();
    }

    // ─── 1. Guardia null/blank ────────────────────────────────────────────────

    @Nested
    @DisplayName("Entradas null y blank se devuelven sin modificar")
    class NullAndBlankInputs {

        @Test
        @DisplayName("sanitizeText() con null devuelve null")
        void shouldReturnNullForNullInput() {
            assertNull(sanitizer.sanitizeText(null));
        }

        @Test
        @DisplayName("sanitizeText() con cadena vacía devuelve cadena vacía")
        void shouldReturnEmptyForEmptyInput() {
            assertEquals("", sanitizer.sanitizeText(""));
        }

        @Test
        @DisplayName("sanitizeText() con cadena de espacios devuelve la misma")
        void shouldReturnBlankForBlankInput() {
            assertEquals("   ", sanitizer.sanitizeText("   "));
        }

        @Test
        @DisplayName("sanitizeLocator() con null devuelve null")
        void shouldReturnNullLocatorForNullInput() {
            assertNull(sanitizer.sanitizeLocator(null));
        }

        @Test
        @DisplayName("sanitizeLocator() delega en sanitizeText() (contenido sensible enmascarado)")
        void shouldDelegateToSanitizeText() {
            String input  = "token=abc123xyz";
            String direct = sanitizer.sanitizeText(input);
            String viaLocator = sanitizer.sanitizeLocator(input);
            assertEquals(direct, viaLocator,
                    "sanitizeLocator debe producir el mismo resultado que sanitizeText");
            assertFalse(viaLocator.contains("abc123xyz"),
                    "El valor del token no debe aparecer en claro");
        }
    }

    // ─── 2. Contenido no sensible pasa intacto ───────────────────────────────

    @Nested
    @DisplayName("Contenido no sensible pasa sin modificación")
    class NonSensitiveContent {

        @Test
        @DisplayName("Locator By.id sin datos sensibles queda igual")
        void shouldNotModifyNonSensitiveLocator() {
            String locator = "By.id: submit-button";
            assertEquals(locator, sanitizer.sanitizeText(locator));
        }

        @Test
        @DisplayName("Texto de log genérico sin patrones sensibles queda igual")
        void shouldNotModifyPlainLogMessage() {
            String msg = "Step executed: click element #login-form at 2026-03-30T12:00:00";
            assertEquals(msg, sanitizer.sanitizeText(msg));
        }

        @Test
        @DisplayName("URL sin query-params sensibles queda igual")
        void shouldNotModifyCleanUrl() {
            String url = "https://api.example.com/v1/scripts?page=1&size=20";
            assertEquals(url, sanitizer.sanitizeText(url));
        }
    }

    // ─── 3. Enmascarado key=value / key:value (SEC-04, SEC-05) ───────────────

    @Nested
    @DisplayName("Enmascarado de pares clave=valor / clave:valor sensibles")
    class KeyValueMasking {

        @ParameterizedTest(name = "keyword: {0}")
        @ValueSource(strings = {
                "password", "passwd", "pwd", "secret", "token",
                "access_token", "refresh_token", "api_key", "apikey",
                "client_secret", "authorization", "bearer", "session_id", "cookie"
        })
        @DisplayName("El valor de un campo sensible es enmascarado (separador '=')")
        void shouldMaskSensitiveKeywordWithEquals(String keyword) {
            String input  = keyword + "=superSecret99";
            String result = sanitizer.sanitizeText(input);
            assertFalse(result.contains("superSecret99"),
                    "El valor sensible no debe aparecer en claro para keyword: " + keyword);
            assertTrue(result.contains(keyword),
                    "La clave debe conservarse en el resultado");
        }

        @ParameterizedTest(name = "keyword: {0}")
        @ValueSource(strings = {"password", "token", "secret", "authorization"})
        @DisplayName("El valor de un campo sensible es enmascarado cuando el separador es ':'")
        void shouldMaskSensitiveKeywordWithColon(String keyword) {
            String input  = keyword + ": myS3cretVal";
            String result = sanitizer.sanitizeText(input);
            assertFalse(result.contains("myS3cretVal"),
                    "El valor sensible no debe aparecer en claro para keyword: " + keyword);
        }

        @Test
        @DisplayName("Lookup es case-insensitive: PASSWORD=xxx también se enmascara")
        void shouldMaskCaseInsensitiveKeywords() {
            String result = sanitizer.sanitizeText("PASSWORD=MySecret123");
            assertFalse(result.contains("MySecret123"));
        }

        @Test
        @DisplayName("La clave y el separador se conservan; solo el valor queda enmascarado")
        void shouldPreserveKeyAndSeparator() {
            String result = sanitizer.sanitizeText("password=abc12345xyz");
            assertTrue(result.startsWith("password="),
                    "La clave y el '=' deben conservarse");
            assertFalse(result.contains("abc12345xyz"));
        }

        @Test
        @DisplayName("Un campo no sensible con '=' no se ve afectado")
        void shouldNotMaskNonSensitiveKeyValue() {
            String input = "username=john&role=admin";
            assertEquals(input, sanitizer.sanitizeText(input),
                    "username y role no son campos sensibles");
        }
    }

    // ─── 4. Query params en URL ───────────────────────────────────────────────

    @Nested
    @DisplayName("Enmascarado de query-params sensibles en URLs")
    class UrlQueryParamMasking {

        @Test
        @DisplayName("token en URL query param se enmascara")
        void shouldMaskTokenQueryParam() {
            String url    = "https://api.example.com/auth?token=eyJhbGciOiJSUzI1NiJ9";
            String result = sanitizer.sanitizeText(url);
            assertFalse(result.contains("eyJhbGciOiJSUzI1NiJ9"),
                    "El valor del token no debe aparecer en claro");
            assertTrue(result.contains("token="),
                    "El nombre del parámetro debe conservarse");
        }

        @Test
        @DisplayName("password en URL query param se enmascara")
        void shouldMaskPasswordQueryParam() {
            String url    = "https://api.example.com/login?username=john&password=S3cret!23";
            String result = sanitizer.sanitizeText(url);
            assertFalse(result.contains("S3cret!23"));
            assertTrue(result.contains("username=john"),
                    "El parámetro no sensible debe conservarse intacto");
        }

        @Test
        @DisplayName("api_key en URL query param se enmascara")
        void shouldMaskApiKeyQueryParam() {
            String url    = "https://api.example.com/data?api_key=key-abcdef12345";
            String result = sanitizer.sanitizeText(url);
            assertFalse(result.contains("key-abcdef12345"));
        }

        @Test
        @DisplayName("session_id en URL query param se enmascara")
        void shouldMaskSessionIdQueryParam() {
            String url    = "https://app.example.com/dashboard?session_id=sess_abc123def456";
            String result = sanitizer.sanitizeText(url);
            assertFalse(result.contains("sess_abc123def456"));
        }
    }

    // ─── 5. Basic Auth en URL ─────────────────────────────────────────────────

    @Nested
    @DisplayName("Enmascarado de credenciales en URLs de Basic Auth")
    class BasicAuthUrlMasking {

        @Test
        @DisplayName("Contraseña en URL https://user:pass@host es enmascarada")
        void shouldMaskBasicAuthPassword() {
            String url    = "https://admin:SuperSecret@db.example.com:5432/prod";
            String result = sanitizer.sanitizeText(url);
            assertFalse(result.contains("SuperSecret"),
                    "La contraseña no debe aparecer en claro");
            assertTrue(result.contains("admin"),
                    "El usuario debe conservarse");
            assertTrue(result.contains("@db.example.com"),
                    "El host debe conservarse");
        }

        @Test
        @DisplayName("Contraseña corta (≤4 chars) en Basic Auth URL queda completamente enmascarada")
        void shouldMaskShortPasswordInBasicAuthUrl() {
            String url    = "http://user:pass@host.local/path";
            String result = sanitizer.sanitizeText(url);
            assertFalse(result.contains("pass"),
                    "La contraseña corta también debe enmascararse");
        }

        @Test
        @DisplayName("URL sin credenciales no se ve afectada")
        void shouldNotModifyUrlWithoutCredentials() {
            String url = "https://api.example.com/v1/health";
            assertEquals(url, sanitizer.sanitizeText(url));
        }
    }

    // ─── 6. Direcciones de email ──────────────────────────────────────────────

    @Nested
    @DisplayName("Enmascarado de direcciones de email (SEC-06)")
    class EmailMasking {

        @Test
        @DisplayName("Email estándar es enmascarado (parte local + dominio)")
        void shouldMaskStandardEmail() {
            String result = sanitizer.sanitizeText("Created by: john.doe@example.com");
            assertFalse(result.contains("john.doe"),
                    "La parte local del email no debe aparecer en claro");
            assertTrue(result.contains("@example.com"),
                    "El dominio debe conservarse");
        }

        @Test
        @DisplayName("Email con parte local larga usa el esquema 'p***e@domain'")
        void shouldUseLongLocalPartMasking() {
            String result = sanitizer.sanitizeText("pepe@test.org");
            // localPart = "pepe" (4 chars > 2) → "p***e@test.org"
            assertTrue(result.contains("@test.org"));
            assertFalse(result.contains("pepe@"));
        }

        @Test
        @DisplayName("Email con parte local corta (≤2 chars) usa '**@domain'")
        void shouldMaskShortLocalPart() {
            String result = sanitizer.sanitizeText("ab@short.io");
            assertTrue(result.contains("**@short.io"),
                    "Parte local de 2 chars debe quedar como '**@domain'");
        }

        @Test
        @DisplayName("Dominio del email se normaliza a minúsculas")
        void shouldLowercaseDomainInEmail() {
            String result = sanitizer.sanitizeText("user@EXAMPLE.COM");
            assertTrue(result.contains("@example.com"),
                    "El dominio debe aparecer en minúsculas tras la sanitización");
        }

        @Test
        @DisplayName("Locator sin email no se modifica")
        void shouldNotModifyLocatorWithoutEmail() {
            String locator = "By.id: user-profile-btn";
            assertEquals(locator, sanitizer.sanitizeText(locator));
        }
    }

    // ─── 7. JWT tokens ────────────────────────────────────────────────────────

    @Nested
    @DisplayName("Enmascarado de JWT tokens")
    class JwtMasking {

        @Test
        @DisplayName("JWT con tres segmentos base64url (≥10 chars c/u) es enmascarado")
        void shouldMaskValidJwtToken() {
            String jwt    = "eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ1c2VyMTIzIiwiaWF0IjoxNjE2MjM5MDIyfQ.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c";
            String result = sanitizer.sanitizeText(jwt);
            assertFalse(result.equals(jwt),
                    "El JWT no debe aparecer en texto plano");
            assertTrue(result.contains("***"),
                    "El resultado debe contener el marcador de enmascaramiento");
        }

        @Test
        @DisplayName("JWT en medio de un mensaje de log también es enmascarado")
        void shouldMaskJwtInLogMessage() {
            String msg    = "Authorization header: Bearer eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ1c2VyIn0.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c";
            String result = sanitizer.sanitizeText(msg);
            assertFalse(result.contains("eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ1c2VyIn0.SflKxwRJSMeKKF2QT4fwpMeJf36POk6yJV_adQssw5c"),
                    "El JWT incrustado en el log no debe aparecer en claro");
        }

        @Test
        @DisplayName("Cadena que parece JWT pero con segmentos cortos (<10 chars) no se enmascara")
        void shouldNotMaskShortSegments() {
            String notJwt = "abc.def.ghi";   // cada segmento < 10 chars
            assertEquals(notJwt, sanitizer.sanitizeText(notJwt));
        }
    }

    // ─── 8. maskValue(): reglas de longitud (via reflexión) ──────────────────

    @Nested
    @DisplayName("maskValue() — reglas de enmascarado por longitud")
    class MaskValueRules {

        @Test
        @DisplayName("null → null")
        void shouldReturnNullForNullValue() throws Exception {
            assertNull(invokeMaskValue(null));
        }

        @Test
        @DisplayName("cadena vacía → cadena vacía")
        void shouldReturnEmptyForEmptyValue() throws Exception {
            assertEquals("", invokeMaskValue(""));
        }

        @Test
        @DisplayName("longitud 1 → '*'")
        void shouldMaskSingleChar() throws Exception {
            assertEquals("*", invokeMaskValue("a"));
        }

        @Test
        @DisplayName("longitud 2 → '**'")
        void shouldMaskTwoChars() throws Exception {
            assertEquals("**", invokeMaskValue("ab"));
        }

        @Test
        @DisplayName("longitud 4 → '****' (umbral ≤4 → todos asteriscos)")
        void shouldMaskFourChars() throws Exception {
            assertEquals("****", invokeMaskValue("abcd"));
        }

        @Test
        @DisplayName("longitud 5 → 'a***e' (umbral 5-8 → primer + *** + último)")
        void shouldMaskFiveChars() throws Exception {
              assertEquals("a***e", invokeMaskValue("abcde"));
        }

        @Test
        @DisplayName("longitud 8 → 'a***h' (límite superior del rango 5-8)")
        void shouldMaskEightChars() throws Exception {
            assertEquals("a***h", invokeMaskValue("abcdefgh"));
        }

        @Test
        @DisplayName("longitud 9 → 'ab***hi' (umbral ≥9 → dos primeros + *** + dos últimos)")
        void shouldMaskNineChars() throws Exception {
            assertEquals("ab***hi", invokeMaskValue("abcdefghi"));
        }

        @Test
        @DisplayName("longitud >9 → primeros 2 + *** + últimos 2")
        void shouldMaskLongValue() throws Exception {
            String result = (String) invokeMaskValue("superSecretValue");
            assertTrue(result.startsWith("su"),    "Los dos primeros caracteres deben conservarse");
            assertTrue(result.endsWith("ue"),      "Los dos últimos caracteres deben conservarse");
            assertTrue(result.contains("***"),     "Debe contener el marcador ***");
            assertFalse(result.contains("perSecretVal"), "El cuerpo no debe aparecer en claro");
        }

        @Test
        @DisplayName("Espacios al inicio/final del valor son recortados antes de enmascarar")
        void shouldTrimBeforeMasking() throws Exception {
            // "  ab  " → trimmed = "ab" (len 2) → "**"
            assertEquals("**", invokeMaskValue("  ab  "));
        }
    }

    // ─── 9. Combinación de múltiples patrones en un mismo texto ──────────────

    @Nested
    @DisplayName("Múltiples patrones sensibles en un mismo texto")
    class CombinedPatterns {
        @Test
        @DisplayName("Token + email en la misma cadena: ambos enmascarados")
        void shouldMaskBothTokenAndEmail() {
            String input  = "request failed: token=abc123DEFGH, notified john.doe@example.com";
            String result = sanitizer.sanitizeText(input);
            assertFalse(result.contains("abc123DEFGH"), "Token no debe aparecer en claro");
            assertFalse(result.contains("john.doe"),    "Email no debe aparecer en claro");
            assertTrue(result.contains("@example.com"), "Dominio debe conservarse");
        }

        @Test
        @DisplayName("password en URL + JWT en header: ambos enmascarados")
        void shouldMaskBothPasswordUrlAndJwt() {
            String input  = "url=https://user:S3cr3tPwd@db.host/api, "
                          + "header=eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ1c2VyMTIzIn0.SflKxwRJSMeKKF2QT4fwpMeJf36POkJV";
            String result = sanitizer.sanitizeText(input);
            assertFalse(result.contains("S3cr3tPwd"),  "Password no debe aparecer en claro");
            assertFalse(result.contains("eyJzdWIiOiJ1c2VyMTIzIn0"), "JWT payload no debe aparecer en claro");
        }

        @Test
        @DisplayName("Múltiples campos sensibles del mismo tipo en el mismo texto")
        void shouldMaskMultipleOccurrencesOfSamePattern() {
            String input  = "token=firstTokenABC123 and token=secondTokenXYZ456";
            String result = sanitizer.sanitizeText(input);
            assertFalse(result.contains("firstTokenABC123"),  "Primer token no debe aparecer en claro");
            assertFalse(result.contains("secondTokenXYZ456"), "Segundo token no debe aparecer en claro");
        }
    }

    // ─── helpers ─────────────────────────────────────────────────────────────

    private Object invokeMaskValue(String value) throws Exception {
        Method method = SelfHealingEvidenceSanitizer.class
                .getDeclaredMethod("maskValue", String.class);
        method.setAccessible(true);
        return method.invoke(sanitizer, value);
    }
}
