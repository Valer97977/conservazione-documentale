package com.example.conservazione.service;

import com.example.conservazione.domain.ConservationRequest;
import com.example.conservazione.domain.RequestStatus;
import com.example.conservazione.domain.StatusHistory;
import com.example.conservazione.dto.ConservationRequestResponse;
import com.example.conservazione.dto.ConservationRequestSummary;
import com.example.conservazione.dto.CreateConservationRequest;
import com.example.conservazione.event.RequestCompletedEvent;
import com.example.conservazione.exception.DuplicateRequestException;
import com.example.conservazione.exception.InvalidStateTransitionException;
import com.example.conservazione.exception.ResourceNotFoundException;
import com.example.conservazione.mapper.ConservationRequestMapper;
import com.example.conservazione.repository.ConservationRequestRepository;
import com.example.conservazione.repository.ConservationRequestSpecifications;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Application service orchestrating the conservation-request lifecycle.
 *
 * <p>All business rules — duplicate prevention, state transitions, history tracking and
 * event publication — live here, keeping controllers thin and the domain rules in one place.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConservationRequestService {

    private final ConservationRequestRepository repository;
    private final ConservationRequestMapper mapper;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Creates a new request in {@link RequestStatus#RECEIVED}.
     *
     * @throws DuplicateRequestException if {@code (producerId, externalId)} already exists
     */
    @Transactional
    public ConservationRequestResponse create(CreateConservationRequest command) {
        log.info("Creating conservation request: producerId={}, externalId={}, documents={}",
                command.producerId(), command.externalId(), command.documents().size());

        // Fast, friendly pre-check. The unique constraint remains the ultimate guard against races.
        if (repository.existsByProducerIdAndExternalId(command.producerId(), command.externalId())) {
            throw new DuplicateRequestException(command.producerId(), command.externalId());
        }

        ConservationRequest request = mapper.toEntity(command);
        request.setStatus(RequestStatus.RECEIVED);
        request.addStatusHistory(StatusHistory.of(null, RequestStatus.RECEIVED, "Request received"));

        ConservationRequest saved = repository.save(request);
        log.info("Conservation request created: id={}", saved.getId());
        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public ConservationRequestResponse getById(Long id) {
        ConservationRequest request = repository.findWithDocumentsById(id)
                .orElseThrow(() -> ResourceNotFoundException.conservationRequest(id));
        return mapper.toResponse(request);
    }

    @Transactional(readOnly = true)
    public Page<ConservationRequestSummary> list(String producerId, RequestStatus status, Pageable pageable) {
        Specification<ConservationRequest> spec = Specification.allOf(
                ConservationRequestSpecifications.hasProducerId(producerId),
                ConservationRequestSpecifications.hasStatus(status)
        );
        return repository.findAll(spec, pageable).map(mapper::toSummary);
    }

    /**
     * Validates a request. On success moves {@code RECEIVED -> VALIDATED}; if the domain
     * checks fail the request is moved to {@code REJECTED} instead of throwing, so the
     * outcome is recorded and observable.
     */
    @Transactional
    public ConservationRequestResponse validate(Long id, String note) {
        ConservationRequest request = load(id);
        log.info("Validating conservation request: id={}, currentStatus={}", id, request.getStatus());

        String rejectionReason = runDomainValidation(request);
        if (rejectionReason != null) {
            log.warn("Validation rejected request id={}: {}", id, rejectionReason);
            transition(request, RequestStatus.REJECTED, "Rejected: " + rejectionReason);
            return mapper.toResponse(request);
        }

        transition(request, RequestStatus.VALIDATED, note != null ? note : "Validation passed");
        return mapper.toResponse(request);
    }

    /**
     * Completes a validated request, moving {@code VALIDATED -> COMPLETED} and publishing a
     * {@link RequestCompletedEvent}.
     */
    @Transactional
    public ConservationRequestResponse complete(Long id, String note) {
        ConservationRequest request = load(id);
        log.info("Completing conservation request: id={}, currentStatus={}", id, request.getStatus());

        transition(request, RequestStatus.COMPLETED, note != null ? note : "Completed");

        eventPublisher.publishEvent(new RequestCompletedEvent(
                request.getId(), request.getProducerId(), request.getExternalId(), Instant.now()));
        return mapper.toResponse(request);
    }

    // --- internals -----------------------------------------------------------------

    private ConservationRequest load(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.conservationRequest(id));
    }

    /**
     * Applies a guarded state transition and appends an audit entry.
     *
     * @throws InvalidStateTransitionException if the transition is not permitted from the current state
     */
    private void transition(ConservationRequest request, RequestStatus target, String note) {
        RequestStatus current = request.getStatus();
        if (!current.canTransitionTo(target)) {
            throw new InvalidStateTransitionException(current, target);
        }
        request.setStatus(target);
        request.addStatusHistory(StatusHistory.of(current, target, note));
        log.info("Conservation request id={} transitioned {} -> {}", request.getId(), current, target);
    }

    /**
     * Server-side domain validation performed at the "validate" step. Returns {@code null}
     * when the request is valid, or a human-readable reason otherwise.
     *
     * <p>Bean Validation already guaranteed structural correctness at creation time; here we
     * re-assert the core invariants that matter for preservation, giving a single, explicit
     * place to grow richer business rules (e.g. allowed MIME types, per-producer policies).</p>
     */
    private String runDomainValidation(ConservationRequest request) {
        if (request.getDocuments().isEmpty()) {
            return "request has no documents";
        }
        boolean allDocumentsValid = request.getDocuments().stream().allMatch(d ->
                d.getFileSize() != null && d.getFileSize() > 0
                        && d.getHash() != null && !d.getHash().isBlank()
                        && d.getDocumentDate() != null && !d.getDocumentDate().isAfter(java.time.LocalDate.now()));
        if (!allDocumentsValid) {
            return "one or more documents have invalid metadata";
        }
        return null;
    }
}
