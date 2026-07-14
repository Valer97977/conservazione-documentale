package com.example.conservazione.repository;

import com.example.conservazione.domain.ConservationRequest;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Data-access for {@link ConservationRequest} aggregates.
 *
 * <p>{@link JpaSpecificationExecutor} powers the dynamic, optional filtering on the list
 * endpoint without hand-written query permutations.</p>
 */
@Repository
public interface ConservationRequestRepository
        extends JpaRepository<ConservationRequest, Long>, JpaSpecificationExecutor<ConservationRequest> {

    /**
     * Duplicate-prevention check on the business key {@code (producerId, externalId)}.
     * Backed by the unique constraint, which is the ultimate guard against races.
     */
    boolean existsByProducerIdAndExternalId(String producerId, String externalId);

    /**
     * Loads the aggregate with its documents eagerly for the detail endpoint. The
     * {@code statusHistory} collection is loaded lazily within the same read transaction —
     * we deliberately fetch only one {@code List} collection here to avoid Hibernate's
     * {@code MultipleBagFetchException} (cannot fetch two bags at once).
     */
    @EntityGraph(attributePaths = {"documents"})
    Optional<ConservationRequest> findWithDocumentsById(Long id);
}
