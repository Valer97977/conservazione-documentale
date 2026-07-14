package com.example.conservazione.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

/**
 * Inbound metadata for a single document within a creation request.
 */
@Schema(description = "Metadati di un singolo documento")
public record DocumentRequest(

        @Schema(example = "fattura_2024_001.pdf")
        @NotBlank(message = "fileName is required")
        String fileName,

        @Schema(example = "application/pdf")
        @NotBlank(message = "mimeType is required")
        String mimeType,

        @Schema(example = "34211")
        @NotNull(message = "fileSize is required")
        @Positive(message = "fileSize must be greater than zero")
        Long fileSize,

        @Schema(example = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08")
        @NotBlank(message = "hash is required")
        String hash,

        @Schema(example = "2024-05-12")
        @NotNull(message = "documentDate is required")
        @PastOrPresent(message = "documentDate cannot be in the future")
        LocalDate documentDate
) {
}
