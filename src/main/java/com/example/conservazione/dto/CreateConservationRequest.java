package com.example.conservazione.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * Payload to create a new conservation request together with its documents.
 */
@Schema(description = "Richiesta di creazione di una conservazione")
public record CreateConservationRequest(

        @Schema(example = "REQ-2024-0001", description = "Identificativo assegnato dal sistema chiamante; univoco per producerId")
        @NotBlank(message = "externalId is required")
        String externalId,

        @Schema(example = "PROD-ACME", description = "Identificativo del produttore/soggetto versante")
        @NotBlank(message = "producerId is required")
        String producerId,

        @Schema(example = "INVOICE", description = "Tipologia documentale")
        @NotBlank(message = "documentType is required")
        String documentType,

        @Schema(description = "Almeno un documento è obbligatorio")
        @NotEmpty(message = "at least one document is required")
        @Valid
        List<DocumentRequest> documents
) {
}
