package com.kraken.services.v1;

import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.TestAutomation;
import com.kraken.repositories.TestAutomationRepository;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TestAutomationDownloadService implements TestAutomationDownloadServiceInterface {

    /** Carpeta donde viven los .feature (ya usada por TestCaseService / EngineExecutor) */
    private static final Path FEATURES_DIR = Paths.get("/app/features").toAbsolutePath();

    private final TestAutomationRepository testAutomationRepository;
    private final SecurityUtils securityUtils;

    /** Reemplaza todo lo que no sea alfanumérico, guion, guion bajo o punto. */
    private String sanitize(String raw) {
        return raw.replaceAll("[^a-zA-Z0-9_.-]", "_");
    }

    /** Devuelve la ruta segura al archivo .feature, añadiendo la extensión solo si falta. */
    private Path resolveFeaturePath(TestAutomation ta) {
        String filename = sanitize(ta.getName());
        if (!filename.endsWith(".feature")) {
            filename += ".feature";
        }
        Path file = FEATURES_DIR.resolve(filename).normalize();
        if (!file.startsWith(FEATURES_DIR)) {
            throw new ResourceNotFoundException("Ruta inválida: " + filename);
        }
        return file;
    }

    @Override
    public Resource getTestAutomationAsResource(String id) {
        String tenantId = securityUtils.getCurrentAuthenticatedUser()
                                       .getProfile()
                                       .getApplication()
                                       .getId();

        TestAutomation tc = testAutomationRepository
                .findByIdAndLibraryApplication_IdAndDeletedAtIsNull(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Test case no encontrado"));

        Path file = resolveFeaturePath(tc);
        if (!Files.exists(file)) {
            throw new ResourceNotFoundException("No existe el archivo " + file.getFileName());
        }

        try {
            byte[] bytes = Files.readAllBytes(file);
            return new ByteArrayResource(bytes) {
                @Override public String getFilename() {
                    return file.getFileName().toString();
                }
            };
        } catch (Exception e) {
            throw new RuntimeException("Error leyendo el feature", e);
        }
    }

    @Override
    public Resource getAllTestAutomationsAsZip() {
        String tenantId = securityUtils.getCurrentAuthenticatedUser()
                                       .getProfile()
                                       .getApplication()
                                       .getId();

        List<TestAutomation> cases = testAutomationRepository
                .findByLibraryApplication_IdAndDeletedAtIsNull(tenantId);

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos)) {

            for (TestAutomation tc : cases) {
                Path file = resolveFeaturePath(tc);
                if (!Files.exists(file)) continue;

                zos.putNextEntry(new ZipEntry(file.getFileName().toString()));
                zos.write(Files.readAllBytes(file));
                zos.closeEntry();
            }
            zos.finish();

            return new ByteArrayResource(baos.toByteArray()) {
                @Override public String getFilename() { return "features.zip"; }
            };

        } catch (Exception e) {
            throw new RuntimeException("Error generando ZIP", e);
        }
    }
}
