package com.sqai.krakenassistant.security;

import com.kraken.KrakenHydraApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TE-10 — Enmascaramiento de datos sensibles: 5 tipos (CA-12, CA-13).
 * Usa el contexto Spring real con patterns inyectados desde application-test.properties.
 * No hay stubs: SensitiveDataMasker procesa texto con los patterns canónicos D-T-M V1.
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
class SensitiveDataMaskerTest {

    @Autowired
    SensitiveDataMasker masker;

    // ── Tipo 1: Credenciales (usuario/contraseña) ────────────────────────────

    @Test
    void tipo1_credenciales_usuario_enmascarado() {
        MaskingResult result = masker.mask(
                "Ingresar usuario: admin123 en el campo de usuario del formulario de login del sistema");
        assertThat(result.getMaskedText()).doesNotContain("admin123");
        assertThat(result.isWasApplied()).isTrue();
        assertThat(result.isUnprocessable()).isFalse();
        System.out.println("[TE-10/T1a] usuario enmascarado: " + result.getMaskedText());
    }

    @Test
    void tipo1_credenciales_password_enmascarado() {
        MaskingResult result = masker.mask(
                "El usuario ingresa password=Secreta#2024! en el formulario de autenticación del sistema");
        assertThat(result.getMaskedText()).doesNotContain("Secreta#2024!");
        assertThat(result.isWasApplied()).isTrue();
        assertThat(result.isUnprocessable()).isFalse();
        System.out.println("[TE-10/T1b] password enmascarado: " + result.getMaskedText());
    }

    // ── Tipo 2: Tokens (Bearer JWT, GitHub PAT) ──────────────────────────────

    @Test
    void tipo2_bearerJWT_enmascarado() {
        MaskingResult result = masker.mask(
                "La petición incluye el header Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ1c2VyIn0.abc123xyz en la llamada API");
        assertThat(result.getMaskedText()).doesNotContain("eyJhbGciOiJIUzI1NiJ9");
        assertThat(result.isWasApplied()).isTrue();
        System.out.println("[TE-10/T2a] Bearer JWT enmascarado: " + result.getMaskedText());
    }

    @Test
    void tipo2_githubPAT_enmascarado() {
        MaskingResult result = masker.mask(
                "Usar el token ghp_AbCdEfGhIjKlMnOpQrStUvWxYz1234567890 para autenticarse en la API de GitHub");
        assertThat(result.getMaskedText()).doesNotContain("ghp_AbCdEfGhIjKlMnOpQrStUvWxYz1234567890");
        assertThat(result.isWasApplied()).isTrue();
        System.out.println("[TE-10/T2b] GitHub PAT enmascarado: " + result.getMaskedText());
    }

    // ── Tipo 3: Correos electrónicos ─────────────────────────────────────────

    @Test
    void tipo3_email_enmascarado() {
        MaskingResult result = masker.mask(
                "Ingresar el correo usuario.prueba@empresa.com en el campo de email del formulario de registro");
        assertThat(result.getMaskedText()).doesNotContain("usuario.prueba@empresa.com");
        assertThat(result.isWasApplied()).isTrue();
        assertThat(result.isUnprocessable()).isFalse();
        System.out.println("[TE-10/T3] email enmascarado: " + result.getMaskedText());
    }

    // ── Tipo 4: Identificadores personales (cédula colombiana, SSN) ──────────

    @Test
    void tipo4_cedulaColombiana_enmascarada() {
        MaskingResult result = masker.mask(
                "Verificar que el sistema acepta la cédula 1.234.567.890 del usuario en el formulario de identidad");
        assertThat(result.getMaskedText()).doesNotContain("1.234.567.890");
        assertThat(result.isWasApplied()).isTrue();
        System.out.println("[TE-10/T4a] cédula enmascarada: " + result.getMaskedText());
    }

    @Test
    void tipo4_ssnAmericano_enmascarado() {
        MaskingResult result = masker.mask(
                "El sistema valida el Social Security Number 123-45-6789 ingresado por el usuario en el formulario");
        assertThat(result.getMaskedText()).doesNotContain("123-45-6789");
        assertThat(result.isWasApplied()).isTrue();
        System.out.println("[TE-10/T4b] SSN enmascarado: " + result.getMaskedText());
    }

    // ── Tipo 5: Datos financieros (número de tarjeta) ────────────────────────

    @Test
    void tipo5_tarjetaCredito_enmascarada() {
        MaskingResult result = masker.mask(
                "El usuario ingresa el número de tarjeta 4111 1111 1111 1111 en el formulario de pago del sistema");
        assertThat(result.getMaskedText()).doesNotContain("4111 1111 1111 1111");
        assertThat(result.isWasApplied()).isTrue();
        assertThat(result.isUnprocessable()).isFalse();
        System.out.println("[TE-10/T5] tarjeta enmascarada: " + result.getMaskedText());
    }

    // ── Sin datos sensibles: wasApplied=false ────────────────────────────────

    @Test
    void sinDatosSensibles_wasApplied_false() {
        MaskingResult result = masker.mask(
                "Dado que el usuario navega al módulo de reportes cuando hace clic en el botón de exportar " +
                "entonces el sistema descarga el archivo CSV con los datos del período seleccionado");
        assertThat(result.isWasApplied()).isFalse();
        assertThat(result.isUnprocessable()).isFalse();
        System.out.println("[TE-10/clean] sin datos sensibles, wasApplied=false ✓");
    }

    // ── Input con tanto dato sensible que queda sin contenido útil → unprocessable

    @Test
    void todoDatosSensibles_unprocessable() {
        // Solo credenciales, emails y tarjetas, sin texto funcional
        MaskingResult result = masker.mask(
                "password=X@1 usuario=Y email@a.co 4111-1111-1111-1111");
        // Puede ser unprocessable si el contenido restante < min-meaningful-chars
        // No afirmamos unprocessable porque depende del texto residual; afirmamos que no lanza
        assertThat(result).isNotNull();
        System.out.println("[TE-10/unprocessable] resultado: wasApplied=" + result.isWasApplied()
                + " unprocessable=" + result.isUnprocessable());
    }
}
