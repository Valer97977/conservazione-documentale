package com.example.conservazione.service;

import com.example.conservazione.domain.ConservationRequest;
import com.example.conservazione.domain.RequestStatus;
import com.example.conservazione.dto.ConservationRequestResponse;
import com.example.conservazione.dto.CreateConservationRequest;
import com.example.conservazione.dto.DocumentRequest;
import com.example.conservazione.event.RequestCompletedEvent;
import com.example.conservazione.exception.DuplicateRequestException;
import com.example.conservazione.exception.InvalidStateTransitionException;
import com.example.conservazione.exception.ResourceNotFoundException;
import com.example.conservazione.mapper.ConservationRequestMapper;
import com.example.conservazione.repository.ConservationRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the service layer. Collaborators are mocked except the mapper, whose logic
 * is deterministic and worth exercising for real.
 */
@ExtendWith(MockitoExtension.class)
class ConservationRequestServiceTest {

    @Mock
    private ConservationRequestRepository repository;

    @Spy
    private ConservationRequestMapper mapper = new ConservationRequestMapper();

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private ConservationRequestService service;

    private CreateConservationRequest validCommand;

    @BeforeEach
    void setUp() {
        validCommand = new CreateConservationRequest(
                "REQ-1", "PROD-1", "INVOICE",
                List.of(new DocumentRequest("f.pdf", "application/pdf", 100L, "abc123", LocalDate.now().minusDays(1)))
        );
    }

    @Test
    @DisplayName("create: persists a new request in RECEIVED and records history")
    void createPersistsRequest() {
        when(repository.existsByProducerIdAndExternalId("PROD-1", "REQ-1")).thenReturn(false);
        when(repository.save(any(ConservationRequest.class))).thenAnswer(inv -> {
            ConservationRequest r = inv.getArgument(0);
            r.setId(42L);
            return r;
        });

        ConservationRequestResponse response = service.create(validCommand);

        assertThat(response.id()).isEqualTo(42L);
        assertThat(response.status()).isEqualTo(RequestStatus.RECEIVED);
        assertThat(response.documents()).hasSize(1);

        ArgumentCaptor<ConservationRequest> captor = ArgumentCaptor.forClass(ConservationRequest.class);
        verify(repository).save(captor.capture());
        ConservationRequest saved = captor.getValue();
        assertThat(saved.getStatus()).isEqualTo(RequestStatus.RECEIVED);
        assertThat(saved.getStatusHistory()).hasSize(1);
        assertThat(saved.getStatusHistory().get(0).getToStatus()).isEqualTo(RequestStatus.RECEIVED);
        assertThat(saved.getDocuments().get(0).getRequest()).isSameAs(saved);
    }

    @Test
    @DisplayName("create: rejects a duplicate (producerId, externalId)")
    void createRejectsDuplicate() {
        when(repository.existsByProducerIdAndExternalId("PROD-1", "REQ-1")).thenReturn(true);

        assertThatThrownBy(() -> service.create(validCommand))
                .isInstanceOf(DuplicateRequestException.class);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("getById: throws when the request does not exist")
    void getByIdNotFound() {
        when(repository.findWithDocumentsById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("validate: moves a valid RECEIVED request to VALIDATED")
    void validateHappyPath() {
        ConservationRequest entity = receivedEntity();
        when(repository.findById(1L)).thenReturn(Optional.of(entity));

        ConservationRequestResponse response = service.validate(1L, "ok");

        assertThat(response.status()).isEqualTo(RequestStatus.VALIDATED);
        assertThat(entity.getStatusHistory().get(entity.getStatusHistory().size() - 1).getToStatus())
                .isEqualTo(RequestStatus.VALIDATED);
    }

    @Test
    @DisplayName("validate: rejects a request whose documents have invalid metadata")
    void validateRejectsInvalidDocuments() {
        ConservationRequest entity = receivedEntity();
        entity.getDocuments().get(0).setHash("   "); // invalid: blank hash
        when(repository.findById(1L)).thenReturn(Optional.of(entity));

        ConservationRequestResponse response = service.validate(1L, null);

        assertThat(response.status()).isEqualTo(RequestStatus.REJECTED);
    }

    @Test
    @DisplayName("complete: moves a VALIDATED request to COMPLETED and publishes an event")
    void completeHappyPath() {
        ConservationRequest entity = receivedEntity();
        entity.setStatus(RequestStatus.VALIDATED);
        when(repository.findById(1L)).thenReturn(Optional.of(entity));

        ConservationRequestResponse response = service.complete(1L, null);

        assertThat(response.status()).isEqualTo(RequestStatus.COMPLETED);
        verify(eventPublisher).publishEvent(any(RequestCompletedEvent.class));
    }

    @Test
    @DisplayName("complete: refuses to complete a request that was never validated")
    void completeFromReceivedFails() {
        ConservationRequest entity = receivedEntity(); // still RECEIVED
        when(repository.findById(1L)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> service.complete(1L, null))
                .isInstanceOf(InvalidStateTransitionException.class);

        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("validate: throws when the request does not exist")
    void validateNotFound() {
        when(repository.findById(anyLong())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.validate(7L, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private ConservationRequest receivedEntity() {
        ConservationRequest entity = mapper.toEntity(validCommand);
        entity.setId(1L);
        entity.setStatus(RequestStatus.RECEIVED);
        return entity;
    }
}
