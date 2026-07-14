package com.example.conservazione.dto;

import com.example.conservazione.domain.RequestStatus;

import java.time.Instant;

/**
 * Outbound representation of a single status transition.
 */
public record StatusHistoryResponse(
        RequestStatus fromStatus,
        RequestStatus toStatus,
        Instant changedAt,
        String note
) {
}
