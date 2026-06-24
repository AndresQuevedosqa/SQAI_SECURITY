package com.kraken.dto.responses.v1;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefinementExportDocumentDTO {
    private byte[] content;
    private String fileName;
    private String contentType;
    private int exportedCount;
}
