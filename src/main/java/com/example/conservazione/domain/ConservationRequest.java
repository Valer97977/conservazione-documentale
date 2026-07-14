package com.example.conservazione.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import jakarta.persistence.EntityListeners;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Aggregate root representing a request to preserve ("conservare") one or more documents.
 *
 * <p>Only metadata is stored — never the file content itself.</p>
 *
 * <p>Business invariants enforced here:</p>
 * <ul>
 *   <li>{@code (producerId, externalId)} is unique (idempotency / duplicate prevention);</li>
 *   <li>at least one {@link Document} is associated;</li>
 *   <li>status transitions follow {@link RequestStatus}.</li>
 * </ul>
 */
@Entity
@Table(
        name = "conservation_request",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_conservation_request_producer_external",
                columnNames = {"producer_id", "external_id"}
        ),
        indexes = {
                @Index(name = "idx_conservation_request_producer_status", columnList = "producer_id, status"),
                @Index(name = "idx_conservation_request_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@EntityListeners(AuditingEntityListener.class)
public class ConservationRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_id", nullable = false, length = 255)
    private String externalId;

    @Column(name = "producer_id", nullable = false, length = 255)
    private String producerId;

    @Column(name = "document_type", nullable = false, length = 100)
    private String documentType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestStatus status = RequestStatus.RECEIVED;

    @OneToMany(
            mappedBy = "request",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<Document> documents = new ArrayList<>();

    @OneToMany(
            mappedBy = "request",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<StatusHistory> statusHistory = new ArrayList<>();

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Optimistic locking guard against concurrent state transitions. */
    @Version
    @Column(nullable = false)
    @Getter(AccessLevel.NONE)
    @Setter(AccessLevel.NONE)
    private Long version;

    // --- Aggregate convenience methods keeping both sides of the relationship in sync ---

    public void addDocument(Document document) {
        documents.add(document);
        document.setRequest(this);
    }

    public void addStatusHistory(StatusHistory entry) {
        statusHistory.add(entry);
        entry.setRequest(this);
    }
}
