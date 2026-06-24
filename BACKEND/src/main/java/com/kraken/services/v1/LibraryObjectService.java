package com.kraken.services.v1;

import com.kraken.dto.requests.v1.LibraryObjectRequestDTO;
import com.kraken.dto.responses.v1.LibraryObjectResponseDTO;
import com.kraken.models.LibraryObject;
import com.kraken.models.LibraryView;
import com.kraken.models.ObjectUpdateAudit;
import com.kraken.models.User;
import com.kraken.repositories.LibraryObjectRepository;
import com.kraken.repositories.LibraryViewRepository;
import com.kraken.repositories.ObjectUpdateAuditRepository;
import com.kraken.repositories.TestAutomationRepository;
import com.kraken.models.TestAutomation;
import com.kraken.utilities.SecurityUtils;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.stream.Collectors;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
/**
 * Servicio para la gestión de objetos de librería ({@link LibraryObject}).
 * Implementa la interfaz y proporciona operaciones
 * de negocio sobre los objetos de librería, incluyendo creación, actualización, consulta y eliminación.

 * Este servicio actúa como puente entre la capa de repositorios y los controladores, encapsulando la lógica de negocio y asegurando que las operaciones sobre objetos de librería
 * se realicen de manera consistente y segura.
 */

@Service
@RequiredArgsConstructor
public class LibraryObjectService implements LibraryObjectServiceInterface {
    private static final Logger logger = LoggerFactory.getLogger(LibraryObjectService.class);
    private static final String FEATURES_FOLDER = "/app/features";
    private static final String LOCAL_FEATURES_FOLDER = "features";
    
    private final LibraryObjectRepository libraryObjectRepository;
    private final LibraryViewRepository libraryViewRepository;
    private final SecurityUtils securityUtils;
    private final ObjectUpdateAuditRepository objectUpdateAuditRepository;
    private final TestAutomationRepository testAutomationRepository;

    @Override
    public List<LibraryObjectResponseDTO> getAllObjects(String libraryViewId) {
        List<LibraryObject> objects;
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String applicationId = currentUser.getProfile().getApplication().getId();
        
        objects = libraryObjectRepository.findByLibraryView_LibraryApplication_Id(applicationId);
        
        return objects.stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public LibraryObjectResponseDTO getObjectById(String id) {
        LibraryObject object = libraryObjectRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Object not found with id: " + id));
        return mapToDTO(object);
    }

    @Override
    @Transactional
    public LibraryObjectResponseDTO createObject(LibraryObjectRequestDTO objectDTO) {
        try {
            LibraryObject object = new LibraryObject();
            object.setName(objectDTO.name());
            object.setType(objectDTO.type());
            object.setValue(objectDTO.value());
            
            if (objectDTO.libraryViewId() != null && !objectDTO.libraryViewId().isBlank()) {
                LibraryView view = libraryViewRepository.findById(objectDTO.libraryViewId())
                        .orElseThrow(() -> new IllegalArgumentException("View not found with id: " + objectDTO.libraryViewId()));
                object.setLibraryView(view);
            }
            
            LibraryObject saved = libraryObjectRepository.save(object);
            // logger.info("Creating object with ID: {}", saved.getId());
            return mapToDTO(saved);
        } catch (Exception e) {
            // logger.error("Error creating library object: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to create library object: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public LibraryObjectResponseDTO updateObject(String id, LibraryObjectRequestDTO objectDTO) {
        LibraryObject existing = libraryObjectRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Object not found with id: " + id));
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String userAppId = currentUser.getProfile().getApplication().getId();
        String objectOrgId = existing.getLibraryView().getLibraryApplication().getOrganizationId();
        String objectAppId = existing.getLibraryView().getLibraryApplication().getId();
        
        // Se guarda el valor anterior para la trazabilidad
        String oldValue = existing.getValue();
        String objectName = existing.getName();
        
        // Se actualizan campos
        existing.setName(objectDTO.name());
        existing.setType(objectDTO.type());
        existing.setValue(objectDTO.value());
        
        if (objectDTO.libraryViewId() != null) {
            LibraryView view = libraryViewRepository.findById(objectDTO.libraryViewId())
                .orElseThrow(() -> new RuntimeException("View not found with id: " + objectDTO.libraryViewId()));
            existing.setLibraryView(view);
        }
        
        LibraryObject updated = libraryObjectRepository.save(existing);
        
        // --- PROPAGACIÓN DE CAMBIO A SCRIPTS RELACIONADOS ---
        String appId = updated.getLibraryView().getLibraryApplication().getId();
        List<TestAutomation> relatedScripts = testAutomationRepository.findByLibraryApplication_IdAndDeletedAtIsNull(appId);
        
        // Actualizar los archivos .feature de las automatizaciones relacionadas
        for (TestAutomation automation : relatedScripts) {
            try {
                updateFeatureFileWithObjectChange(automation, objectName, oldValue, updated.getValue());
            } catch (Exception e) {
                logger.error("Error updating feature file for automation '{}': {}", automation.getName(), e.getMessage());
                // Continuar con la siguiente automatización en lugar de fallar
            }
        }
        
        // --- AUDITORÍA ---
        ObjectUpdateAudit audit = ObjectUpdateAudit.builder()
            .userId(currentUser.getId())
            .organizationId(objectOrgId)
            .applicationId(userAppId)
            .objectName(existing.getName())
            .oldValue(oldValue)
            .newValue(existing.getValue())
            .build();
        objectUpdateAuditRepository.save(audit);
        
        return mapToDTO(updated);
    }

    /**
     * Actualiza el archivo .feature de una automatización reemplazando las referencias
     * del objeto que fue modificado con el nuevo valor.
     */
    private void updateFeatureFileWithObjectChange(TestAutomation automation, String objectName,
                                                    String oldValue, String newValue) throws Exception {
        String featureName = automation.getName();
        if (!featureName.endsWith(".feature")) {
            featureName += ".feature";
        }

        Path featurePath = resolveFeaturePath(featureName);

        if (featurePath == null) {
            logger.warn("Feature file not found for automation '{}' in any known path", automation.getName());
            return;
        }

        // Leer el contenido del archivo
        String content = Files.readString(featurePath);

        String updatedContent = content;
        if (oldValue != null && !oldValue.isBlank()) {
            updatedContent = updatedContent.replace(oldValue, newValue == null ? "" : newValue);
        }

        // Soporte adicional por si el script guarda referencias por nombre del objeto.
        if (objectName != null && !objectName.isBlank()) {
            String safeNewValue = newValue == null ? "" : newValue;
            updatedContent = updatedContent
                    .replace("{{" + objectName + "}}", safeNewValue)
                    .replace("${" + objectName + "}", safeNewValue)
                    .replace("[[" + objectName + "]]", safeNewValue);
        }

        // Si el contenido cambió, escribir el archivo actualizado
        if (!content.equals(updatedContent)) {
            Files.writeString(featurePath, updatedContent);
            logger.info("Updated feature file '{}': object='{}' old='{}' new='{}'", 
                    featurePath, objectName, oldValue, newValue);
        }
    }

    private Path resolveFeaturePath(String featureName) {
        LinkedHashSet<Path> candidates = new LinkedHashSet<>();
        candidates.add(Paths.get(FEATURES_FOLDER, featureName));
        candidates.add(Paths.get(LOCAL_FEATURES_FOLDER, featureName));

        String cwd = System.getProperty("user.dir");
        if (cwd != null && !cwd.isBlank()) {
            Path base = Paths.get(cwd);
            candidates.add(base.resolve("features").resolve(featureName));
            candidates.add(base.resolve("app").resolve("features").resolve(featureName));
        }

        for (Path candidate : new ArrayList<>(candidates)) {
            if (Files.exists(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    @Override
    @Transactional
    public void deleteObject(String id) {
        if (!libraryObjectRepository.existsById(id)) {
            throw new RuntimeException("Object not found with id: " + id);
        }
        libraryObjectRepository.deleteById(id);
    }

    private LibraryObjectResponseDTO mapToDTO(LibraryObject object) {
        String libraryViewId = object.getLibraryView() != null ? object.getLibraryView().getId() : null;
        String appId = object.getLibraryView() != null && object.getLibraryView().getLibraryApplication() != null 
                ? object.getLibraryView().getLibraryApplication().getId() 
                : null;
                
        return new LibraryObjectResponseDTO(
                object.getId(),
                object.getName(),
                object.getType(),
                object.getValue(),
                libraryViewId,
                appId
        );
    }
}