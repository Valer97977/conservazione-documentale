package com.example.conservazione.controller;

import com.example.conservazione.domain.RequestStatus;
import com.example.conservazione.dto.ConservationRequestResponse;
import com.example.conservazione.dto.ConservationRequestSummary;
import com.example.conservazione.dto.CreateConservationRequest;
import com.example.conservazione.dto.PagedResponse;
import com.example.conservazione.dto.StatusChangeRequest;
import com.example.conservazione.service.ConservationRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

/**
 * REST API for conservation requests.
 */
@RestController
@RequestMapping("/api/v1/conservation-requests")
@RequiredArgsConstructor
@Tag(name = "Conservation Requests", description = "Gestione delle richieste di conservazione documentale")
@SecurityRequirement(name = "bearer-jwt")
public class ConservationRequestController {

    private final ConservationRequestService service;

    @Operation(summary = "Crea una nuova richiesta di conservazione")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Richiesta creata"),
            @ApiResponse(responseCode = "400", description = "Payload non valido", content = @io.swagger.v3.oas.annotations.media.Content),
            @ApiResponse(responseCode = "409", description = "Richiesta duplicata (producerId + externalId)", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    @PostMapping
    public ResponseEntity<ConservationRequestResponse> create(
            @Valid @RequestBody CreateConservationRequest request,
            UriComponentsBuilder uriBuilder) {

        ConservationRequestResponse created = service.create(request);
        URI location = uriBuilder.path("/api/v1/conservation-requests/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @Operation(summary = "Recupera il dettaglio di una richiesta")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Richiesta trovata"),
            @ApiResponse(responseCode = "404", description = "Richiesta non trovata", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    @GetMapping("/{id}")
    public ResponseEntity<ConservationRequestResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(service.getById(id));
    }

    @Operation(summary = "Elenca le richieste con paginazione e filtri opzionali per producerId e status")
    @GetMapping
    public ResponseEntity<PagedResponse<ConservationRequestSummary>> list(
            @Parameter(description = "Filtro opzionale per produttore")
            @RequestParam(required = false) String producerId,
            @Parameter(description = "Filtro opzionale per stato")
            @RequestParam(required = false) RequestStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        Page<ConservationRequestSummary> page = service.list(producerId, status, pageable);
        return ResponseEntity.ok(PagedResponse.from(page));
    }

    @Operation(summary = "Valida una richiesta (RECEIVED -> VALIDATED oppure REJECTED)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Richiesta validata o respinta"),
            @ApiResponse(responseCode = "404", description = "Richiesta non trovata", content = @io.swagger.v3.oas.annotations.media.Content),
            @ApiResponse(responseCode = "409", description = "Transizione di stato non consentita", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    @PostMapping("/{id}/validate")
    public ResponseEntity<ConservationRequestResponse> validate(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) StatusChangeRequest body) {
        String note = body != null ? body.note() : null;
        return ResponseEntity.ok(service.validate(id, note));
    }

    @Operation(summary = "Completa una richiesta (VALIDATED -> COMPLETED)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Richiesta completata"),
            @ApiResponse(responseCode = "404", description = "Richiesta non trovata", content = @io.swagger.v3.oas.annotations.media.Content),
            @ApiResponse(responseCode = "409", description = "Transizione di stato non consentita", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    @PostMapping("/{id}/complete")
    public ResponseEntity<ConservationRequestResponse> complete(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) StatusChangeRequest body) {
        String note = body != null ? body.note() : null;
        return ResponseEntity.ok(service.complete(id, note));
    }
}
