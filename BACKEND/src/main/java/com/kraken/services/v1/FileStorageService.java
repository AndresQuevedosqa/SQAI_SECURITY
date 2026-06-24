package com.kraken.services.v1;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

@Service
public class FileStorageService {

    @Value("${file.upload.dir:uploads}")
    private String uploadDir;

    public StoredFile store(MultipartFile multipartFile) throws IOException {
        if (multipartFile == null || multipartFile.isEmpty()) {
            throw new IllegalArgumentException("No file provided");
        }

        String originalFilename = StringUtils.cleanPath(multipartFile.getOriginalFilename() == null ? "file" : multipartFile.getOriginalFilename());
        String ext = "";
        int dot = originalFilename.lastIndexOf('.');
        if (dot != -1 && dot < originalFilename.length() - 1) {
            ext = originalFilename.substring(dot + 1);
        }

        String randomName = UUID.randomUUID().toString().replace("-", "");
        String storedFilename = (ext.isBlank() ? randomName : randomName + "." + ext);

        Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
        // Asegura que el directorio base exista
        Files.createDirectories(base);
        Path target = base.resolve(storedFilename).normalize();
        // Asegura que el directorio padre del target exista (defensivo)
        Files.createDirectories(target.getParent());

        // Escribe el archivo en disco
        multipartFile.transferTo(target);

        return new StoredFile(originalFilename, storedFilename, ext, multipartFile.getSize());
    }

    @Getter
    public static class StoredFile {
        private final String originalFilename;
        private final String storedFilename;
        private final String extension;
        private final long size;

        public StoredFile(String originalFilename, String storedFilename, String extension, long size) {
            this.originalFilename = originalFilename;
            this.storedFilename = storedFilename;
            this.extension = extension;
            this.size = size;
        }
    }
}
