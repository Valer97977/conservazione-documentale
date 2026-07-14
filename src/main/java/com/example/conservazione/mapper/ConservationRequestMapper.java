package com.example.conservazione.mapper;

import com.example.conservazione.domain.ConservationRequest;
import com.example.conservazione.domain.Document;
import com.example.conservazione.domain.StatusHistory;
import com.example.conservazione.dto.ConservationRequestResponse;
import com.example.conservazione.dto.ConservationRequestSummary;
import com.example.conservazione.dto.CreateConservationRequest;
import com.example.conservazione.dto.DocumentRequest;
import com.example.conservazione.dto.DocumentResponse;
import com.example.conservazione.dto.StatusHistoryResponse;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * Translates between domain entities and transport DTOs.
 *
 * <p>Kept as an explicit, dependency-free component (rather than MapStruct) so the mapping
 * logic is fully visible and trivially testable. Swapping in MapStruct later is mechanical.</p>
 */
@Component
public class ConservationRequestMapper {

    /** Builds a new aggregate (in RECEIVED state) from a creation payload. */
    public ConservationRequest toEntity(CreateConservationRequest dto) {
        ConservationRequest request = new ConservationRequest();
        request.setExternalId(dto.externalId());
        request.setProducerId(dto.producerId());
        request.setDocumentType(dto.documentType());
        dto.documents().stream()
                .map(this::toDocument)
                .forEach(request::addDocument);
        return request;
    }

    private Document toDocument(DocumentRequest dto) {
        Document document = new Document();
        document.setFileName(dto.fileName());
        document.setMimeType(dto.mimeType());
        document.setFileSize(dto.fileSize());
        document.setHash(dto.hash());
        document.setDocumentDate(dto.documentDate());
        return document;
    }

    public ConservationRequestResponse toResponse(ConservationRequest entity) {
        List<DocumentResponse> documents = entity.getDocuments().stream()
                .map(this::toDocumentResponse)
                .toList();

        List<StatusHistoryResponse> history = entity.getStatusHistory().stream()
                .sorted(Comparator.comparing(StatusHistory::getChangedAt))
                .map(this::toHistoryResponse)
                .toList();

        return new ConservationRequestResponse(
                entity.getId(),
                entity.getExternalId(),
                entity.getProducerId(),
                entity.getDocumentType(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                documents,
                history
        );
    }

    /** Lightweight mapping for list views — does not touch the documents collection. */
    public ConservationRequestSummary toSummary(ConservationRequest entity) {
        return new ConservationRequestSummary(
                entity.getId(),
                entity.getExternalId(),
                entity.getProducerId(),
                entity.getDocumentType(),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private DocumentResponse toDocumentResponse(Document document) {
        return new DocumentResponse(
                document.getId(),
                document.getFileName(),
                document.getMimeType(),
                document.getFileSize(),
                document.getHash(),
                document.getDocumentDate()
        );
    }

    private StatusHistoryResponse toHistoryResponse(StatusHistory entry) {
        return new StatusHistoryResponse(
                entry.getFromStatus(),
                entry.getToStatus(),
                entry.getChangedAt(),
                entry.getNote()
        );
    }
}
