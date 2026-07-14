package com.example.conservazione.repository;

import com.example.conservazione.domain.ConservationRequest;
import com.example.conservazione.domain.RequestStatus;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

/**
 * Composable, null-safe filters for the list endpoint. Each factory returns {@code null}
 * when the corresponding filter is absent, so callers can chain them with
 * {@link Specification#allOf} and only active filters contribute to the WHERE clause.
 */
public final class ConservationRequestSpecifications {

    private ConservationRequestSpecifications() {
    }

    public static Specification<ConservationRequest> hasProducerId(String producerId) {
        if (!StringUtils.hasText(producerId)) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("producerId"), producerId);
    }

    public static Specification<ConservationRequest> hasStatus(RequestStatus status) {
        if (status == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }
}
