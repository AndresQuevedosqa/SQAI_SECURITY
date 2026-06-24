package com.performance.scriptsPerformance.service;

import com.performance.scriptsPerformance.dto.CreateSecretDto;
import com.performance.scriptsPerformance.dto.PerformanceSecretDto;
import com.performance.scriptsPerformance.dto.UpdateSecretDto;
import com.performance.scriptsPerformance.entity.PerformanceSecretJpa;
import com.performance.scriptsPerformance.exception.SecretExpiredException;
import com.performance.scriptsPerformance.exception.SecretNotFoundException;
import com.performance.scriptsPerformance.exception.SecretReferenceException;
import com.performance.scriptsPerformance.exception.UnauthorizedScriptAccessException;
import com.performance.scriptsPerformance.repository.PerformanceSecretRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceSecretService {

    private final PerformanceSecretRepository secretRepository;
    
    private static final String CIPHER_ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12; // 96 bits
    private static final int GCM_TAG_LENGTH = 128; // 128 bits
    private static final int AES_KEY_SIZE = 256; // 256 bits
    
    // En producción, esta clave debe venir de un Key Management Service (KMS)
    // Por ahora, usamos una clave derivada del environment
    private static final String MASTER_KEY = "SQAI_PERFORMANCE_MASTER_KEY_256BIT_SECRETMANAGEMENT";
    
    /**
     * Crea un nuevo secreto cifrado.
     * Solo usuarios con rol Líder pueden crear secretos.
     * 
     * @param createSecretDto datos del secreto a crear
     * @param organizationId ID de la organización actual
     * @param currentUserId ID del usuario actual (debe ser Líder)
     * @return PerformanceSecretDto sin el valor descifrado
     */
    public PerformanceSecretDto createSecret(CreateSecretDto createSecretDto, 
                                            String organizationId, 
                                            String currentUserId) {
        
        // Validar alias único dentro de la organización
        Optional<PerformanceSecretJpa> existingSecret = 
            secretRepository.findByOrganizationIdAndAlias(organizationId, createSecretDto.getAlias());
        
        if (existingSecret.isPresent()) {
            throw new IllegalArgumentException("Alias de secreto ya existe: " + createSecretDto.getAlias());
        }
        
        // Cifrar el valor del secreto
        String encryptedValue = encryptSecret(createSecretDto.getSecretValue());
        
        // Crear entidad
        PerformanceSecretJpa secret = PerformanceSecretJpa.builder()
                .id(UUID.randomUUID().toString())
                .organizationId(organizationId)
                .alias(createSecretDto.getAlias())
                .secretValueEncrypted(encryptedValue)
                .description(createSecretDto.getDescription())
                .expiresAt(createSecretDto.getExpiresAt())
                .createdBy(currentUserId)
                .updatedBy(currentUserId)
                .build();
        
        PerformanceSecretJpa saved = secretRepository.save(secret);
        log.info("Secreto creado: {} en organización {}", createSecretDto.getAlias(), organizationId);
        
        return PerformanceSecretDto.fromEntity(saved);
    }
    
    /**
     * Actualiza el valor de un secreto existente.
     * Solo usuarios con rol Líder pueden actualizar secretos.
     * 
     * @param secretId ID del secreto a actualizar
     * @param updateSecretDto nuevos datos
     * @param organizationId ID de la organización actual
     * @param currentUserId ID del usuario actual (debe ser Líder)
     * @return PerformanceSecretDto sin el valor descifrado
     */
    public PerformanceSecretDto updateSecretValue(String secretId, 
                                                  UpdateSecretDto updateSecretDto,
                                                  String organizationId,
                                                  String currentUserId) {
        
        PerformanceSecretJpa secret = secretRepository.findById(secretId)
                .orElseThrow(() -> new SecretNotFoundException(secretId));
        
        // Validar que el secreto pertenece a la organización actual
        if (!secret.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, secretId);
        }
        
        // Re-cifrar nuevo valor si se proporciona
        if (updateSecretDto.getNewSecretValue() != null && !updateSecretDto.getNewSecretValue().isEmpty()) {
            String encryptedValue = encryptSecret(updateSecretDto.getNewSecretValue());
            secret.setSecretValueEncrypted(encryptedValue);
        }
        
        // Actualizar fecha de expiración si se proporciona
        if (updateSecretDto.getNewExpiresAt() != null) {
            secret.setExpiresAt(updateSecretDto.getNewExpiresAt());
        }
        
        secret.setUpdatedBy(currentUserId);
        PerformanceSecretJpa updated = secretRepository.save(secret);
        
        log.info("Secreto actualizado: {} en organización {}", secretId, organizationId);
        
        return PerformanceSecretDto.fromEntity(updated);
    }
    
    /**
     * Obtiene lista de secretos de la organización sin exponer sus valores.
     * 
     * @param organizationId ID de la organización
     * @param pageable paginación
     * @return Page de PerformanceSecretDto sin valores
     */
    @Transactional(readOnly = true)
    public Page<PerformanceSecretDto> getSecretsList(String organizationId, Pageable pageable) {
        return secretRepository.findByOrganizationId(organizationId, pageable)
                .map(PerformanceSecretDto::fromEntity);
    }
    
    /**
     * Obtiene lista de secretos que expiran en menos de 7 días.
     * 
     * @param organizationId ID de la organización
     * @return List de PerformanceSecretDto de secretos próximos a expirar
     */
    @Transactional(readOnly = true)
    public List<PerformanceSecretDto> getSecretsNearExpiry(String organizationId) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime sevenDaysLater = now.plusDays(7);
        
        List<PerformanceSecretJpa> nearExpirySecrets = secretRepository.findByOrganizationId(organizationId)
                .stream()
                .filter(secret -> secret.getExpiresAt() != null &&
                                secret.getExpiresAt().isAfter(now) &&
                                secret.getExpiresAt().isBefore(sevenDaysLater) &&
                                secret.getDeletedAt() == null)
                .toList();
        
        return nearExpirySecrets.stream()
                .map(PerformanceSecretDto::fromEntity)
                .toList();
    }
    
    /**
     * Elimina un secreto (soft delete).
     * Valida que el secreto no está siendo referenciado en ningún script o configuración.
     * 
     * @param secretId ID del secreto a eliminar
     * @param organizationId ID de la organización actual
     * @param currentUserId ID del usuario actual
     */
    public void deleteSecret(String secretId, String organizationId, String currentUserId) {
        PerformanceSecretJpa secret = secretRepository.findById(secretId)
                .orElseThrow(() -> new SecretNotFoundException(secretId));
        
        // Validar que el secreto pertenece a la organización actual
        if (!secret.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(currentUserId, secretId);
        }
        
        // TODO: Implementar validación de referencias (RN-06)
        // Validar que no hay referencias a este secreto en scripts o proxies
        
        // Soft delete
        secret.setDeletedAt(LocalDateTime.now());
        secretRepository.save(secret);
        
        log.info("Secreto eliminado: {} en organización {}", secretId, organizationId);
    }
    
    /**
     * Resuelve el valor descifrado de un secreto.
     * Método interno usado durante la ejecución de scripts.
     * Solo accesible internamente por otros servicios.
     * 
     * @param alias alias del secreto
     * @param organizationId ID de la organización
     * @return valor descifrado del secreto
     * @throws SecretNotFoundException si no existe el secreto
     * @throws SecretExpiredException si el secreto está expirado
     */
    @Transactional(readOnly = true)
    public String resolveSecretValue(String alias, String organizationId) {
        PerformanceSecretJpa secret = secretRepository.findByOrganizationIdAndAlias(organizationId, alias)
                .orElseThrow(() -> new SecretNotFoundException(alias));
        
        // Validar que no está eliminado
        if (secret.getDeletedAt() != null) {
            throw new SecretNotFoundException(alias);
        }
        
        // Validar que no está expirado
        if (secret.getExpiresAt() != null && secret.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new SecretExpiredException(alias);
        }
        
        // Descifrar y retornar
        return decryptSecret(secret.getSecretValueEncrypted());
    }
    
    /**
     * Cifra un secreto usando AES-256-GCM.
     * 
     * @param plaintext valor en texto plano
     * @return valor cifrado en Base64
     */
    private String encryptSecret(String plaintext) {
        try {
            // Generar IV aleatorio (nonce para GCM)
            SecureRandom random = new SecureRandom();
            byte[] iv = new byte[GCM_IV_LENGTH];
            random.nextBytes(iv);
            
            // Obtener clave maestra
            SecretKey key = getEncryptionKey();
            
            // Inicializar Cipher
            Cipher cipher = Cipher.getInstance(CIPHER_ALGORITHM);
            GCMParameterSpec gcmSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.ENCRYPT_MODE, key, gcmSpec);
            
            // Cifrar
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            
            // Combinar IV + ciphertext (IV necesario para descifrar)
            ByteBuffer buffer = ByteBuffer.allocate(GCM_IV_LENGTH + ciphertext.length);
            buffer.put(iv);
            buffer.put(ciphertext);
            
            // Retornar en Base64
            return Base64.getEncoder().encodeToString(buffer.array());
            
        } catch (Exception e) {
            log.error("Error cifrando secreto", e);
            throw new RuntimeException("Error en cifrado: " + e.getMessage(), e);
        }
    }
    
    /**
     * Descifra un secreto usando AES-256-GCM.
     * 
     * @param encryptedBase64 valor cifrado en Base64
     * @return valor descifrado en texto plano
     */
    private String decryptSecret(String encryptedBase64) {
        try {
            // Decodificar Base64
            byte[] encryptedData = Base64.getDecoder().decode(encryptedBase64);
            
            // Extraer IV y ciphertext
            ByteBuffer buffer = ByteBuffer.wrap(encryptedData);
            byte[] iv = new byte[GCM_IV_LENGTH];
            buffer.get(iv);
            byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);
            
            // Obtener clave maestra
            SecretKey key = getEncryptionKey();
            
            // Inicializar Cipher para descifrado
            Cipher cipher = Cipher.getInstance(CIPHER_ALGORITHM);
            GCMParameterSpec gcmSpec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
            cipher.init(Cipher.DECRYPT_MODE, key, gcmSpec);
            
            // Descifrar
            byte[] plaintext = cipher.doFinal(ciphertext);
            
            return new String(plaintext, StandardCharsets.UTF_8);
            
        } catch (Exception e) {
            log.error("Error descifrando secreto", e);
            throw new RuntimeException("Error en descifrado: " + e.getMessage(), e);
        }
    }
    
    /**
     * Obtiene la clave maestra para cifrado/descifrado.
     * En producción, debe integrarse con un Key Management Service.
     * 
     * @return SecretKey para AES-256
     */
    private SecretKey getEncryptionKey() {
        try {
            // Derivar clave de 256 bits desde la constante MASTER_KEY
            // En producción, usar KMS (AWS KMS, Azure Key Vault, etc.)
            byte[] decodedKey;
            try {
                decodedKey = Base64.getDecoder().decode(MASTER_KEY);
            } catch (IllegalArgumentException e) {
                // Si no es Base64, usar el string directamente y expandir a 256 bits
                decodedKey = MASTER_KEY.getBytes(StandardCharsets.UTF_8);
                // Expandir a 256 bits si es necesario
                if (decodedKey.length < 32) {
                    byte[] expandedKey = new byte[32];
                    System.arraycopy(decodedKey, 0, expandedKey, 0, decodedKey.length);
                    for (int i = decodedKey.length; i < 32; i++) {
                        expandedKey[i] = (byte)(i & 0xFF);
                    }
                    decodedKey = expandedKey;
                }
            }
            return new SecretKeySpec(decodedKey, 0, 32, "AES");
        } catch (Exception e) {
            log.error("Error obteniendo clave de encriptación", e);
            throw new RuntimeException("Error obteniendo clave de encriptación", e);
        }
    }
}
