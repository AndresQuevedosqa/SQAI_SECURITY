package com.kraken.services.v1;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CredentialServiceTest {

    @Test
    void encryptThenDecrypt_returnsOriginalValue() {
        CredentialService service = new CredentialService("feat06-master-secret-for-tests", new java.security.SecureRandom());

        String plaintext = "jira-api-token-123";
        CredentialService.EncryptionResult encrypted = service.encrypt(plaintext);
        String decrypted = service.decrypt(encrypted.encryptedSecret(), encrypted.iv());

        assertEquals(plaintext, decrypted);
        assertNotEquals(plaintext, encrypted.encryptedSecret());
        assertNotNull(encrypted.iv());
    }

    @Test
    void twoEncryptsOfSamePlaintext_produceDifferentIVs() {
        CredentialService service = new CredentialService("feat06-master-secret-for-tests", new java.security.SecureRandom());

        String plaintext = "same-credential";
        CredentialService.EncryptionResult first = service.encrypt(plaintext);
        CredentialService.EncryptionResult second = service.encrypt(plaintext);

        assertNotEquals(first.iv(), second.iv());
        assertNotEquals(first.encryptedSecret(), second.encryptedSecret());
        assertEquals(plaintext, service.decrypt(first.encryptedSecret(), first.iv()));
        assertEquals(plaintext, service.decrypt(second.encryptedSecret(), second.iv()));
    }

    @Test
    void missingMasterSecret_throwsException() {
        CredentialService service = new CredentialService("", new java.security.SecureRandom());

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.encrypt("x"));
        assertTrue(ex.getMessage().contains("INTEGRATION_CREDENTIALS_SECRET"));
    }

    @Test
    void credentials_toString_returnsREDACTED() {
        Credentials credentials = new Credentials("super-secret", "user@test.com");

        String text = credentials.toString();

        assertTrue(text.contains("REDACTED"));
        assertFalse(text.contains("super-secret"));
        assertFalse(text.contains("user@test.com"));
    }

    @Test
    void credentials_isNotSerializableToJson() throws Exception {
        Credentials credentials = new Credentials("super-secret", "user@test.com");
        ObjectMapper objectMapper = new ObjectMapper();

        String json = objectMapper.writeValueAsString(credentials);

        assertEquals("{}", json);
    }
}
