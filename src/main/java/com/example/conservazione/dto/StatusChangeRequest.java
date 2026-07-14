package com.example.conservazione.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * Optional payload for workflow actions (validate / complete), carrying a free-text note
 * that is recorded in the status history.
 */
@Schema(description = "Nota opzionale associata al cambio di stato")
public record StatusChangeRequest(

        @Schema(example = "Validazione automatica superata", nullable = true)
        @Size(max = 500, message = "note must be at most 500 characters")
        String note
) {
}
