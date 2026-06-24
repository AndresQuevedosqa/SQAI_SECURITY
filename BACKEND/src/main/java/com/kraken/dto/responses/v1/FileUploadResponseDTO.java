package com.kraken.dto.responses.v1;

import lombok.AllArgsConstructor;
import lombok.Data;
// Este DTO se encarga de cargar el archivo con su extensión y tamaño
@Data
@AllArgsConstructor
public class FileUploadResponseDTO {
    private String path;
    private String name;
    private String extension;
    private long size;
}

