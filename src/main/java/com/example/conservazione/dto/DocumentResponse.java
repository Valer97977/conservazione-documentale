package com.example.conservazione.dto;

import java.time.LocalDate;

/**
 * Outbound representation of a document's metadata.
 */
public record DocumentResponse(
        Long id,
        String fileName,
        String mimeType,
        Long fileSize,
        String hash,
        LocalDate documentDate
) {
}
