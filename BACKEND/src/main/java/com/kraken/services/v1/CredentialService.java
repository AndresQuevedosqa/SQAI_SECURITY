package com.kraken.services.v1;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * FEAT-06 B-04: Servicio de cifrado de credenciales con AES-256-GCM.
 *
 * Requisitos:
 * - Clave maestra desde env var INTEGRATION_CREDENTIALS_SECRET
 * - IV único de 12 bytes por operación
 * - Salida en Base64 para almacenamiento en BD
 */
@Service
public class CredentialService {

    private static final String AES_ALGO = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;
    private static final int GCM_IV_BYTES = 12;

    private final String masterSecret;
    private final SecureRandom secureRandom;

    @Autowired
    public CredentialService(@Value("${INTEGRATION_CREDENTIALS_SECRET:}") String masterSecret) {
        this(masterSecret, new SecureRandom());
    }

    // Visible for tests
    CredentialService(String masterSecret, SecureRandom secureRandom) {
        this.masterSecret = masterSecret;
        this.secureRandom = secureRandom;
    }

    public EncryptionResult encrypt(String plaintext) {
        validateMasterSecret();
        if (plaintext == null) {
            throw new IllegalArgumentException("Plaintext cannot be null");
        }

        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(AES_ALGO);
            cipher.init(Cipher.ENCRYPT_MODE, buildKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            return new EncryptionResult(
                Base64.getEncoder().encodeToString(encrypted),
                Base64.getEncoder().encodeToString(iv)
            );
        } catch (Exception e) {
            throw new IllegalStateException("Error encrypting credential", e);
        }
    }

    public String decrypt(String encryptedSecret, String iv) {
        validateMasterSecret();
        if (encryptedSecret == null || iv == null) {
            throw new IllegalArgumentException("encryptedSecret and iv are required");
        }

        try {
            byte[] cipherBytes = Base64.getDecoder().decode(encryptedSecret);
            byte[] ivBytes = Base64.getDecoder().decode(iv);

            Cipher cipher = Cipher.getInstance(AES_ALGO);
            cipher.init(Cipher.DECRYPT_MODE, buildKey(), new GCMParameterSpec(GCM_TAG_BITS, ivBytes));
            byte[] plainBytes = cipher.doFinal(cipherBytes);

            return new String(plainBytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Error decrypting credential", e);
        }
    }

    private SecretKeySpec buildKey() throws Exception {
        // Normaliza cualquier tamaño de secreto a 256 bits.
        byte[] hash = MessageDigest.getInstance("SHA-256")
            .digest(masterSecret.getBytes(StandardCharsets.UTF_8));
        return new SecretKeySpec(hash, "AES");
    }

    private void validateMasterSecret() {
        if (masterSecret == null || masterSecret.isBlank()) {
            throw new IllegalStateException("INTEGRATION_CREDENTIALS_SECRET is not configured");
        }
    }

    public record EncryptionResult(String encryptedSecret, String iv) {
    }
}
