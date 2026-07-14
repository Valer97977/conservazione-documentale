package com.example.conservazione.dto;

import com.example.conservazione.domain.RequestStatus;

import java.time.Instant;
import java.util.List;

/**
 * Full outbound representation of a conservation request (detail view).
 */
public record ConservationRequestResponse(
        Long id,
        String externalId,
        String producerId,
        String documentType,
        RequestStatus status,
        Instant createdAt,
        Instant updatedAt,
        List<DocumentResponse> documents,
        List<StatusHistoryResponse> statusHistory
) {
}
