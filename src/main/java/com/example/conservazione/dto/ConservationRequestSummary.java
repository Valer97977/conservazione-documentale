package com.example.conservazione.dto;

import com.example.conservazione.domain.RequestStatus;

import java.time.Instant;

/**
 * Lightweight projection used by the list endpoint.
 *
 * <p>Documents are intentionally omitted here: the list must scale to millions of rows, and
 * eagerly loading each request's documents would cause an N+1 explosion. Callers fetch the
 * full aggregate (with documents) via the detail endpoint.</p>
 */
public record ConservationRequestSummary(
        Long id,
        String externalId,
        String producerId,
        String documentType,
        RequestStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}
