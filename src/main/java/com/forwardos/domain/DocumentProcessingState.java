package com.forwardos.domain;

import com.forwardos.domain.enums.ProcessingStatus;
import com.forwardos.domain.enums.ProcessingStep;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One-Table Orchestrator — the core of ForwardOS.
 * Single source of truth for the entire document processing lifecycle.
 * Uses optimistic locking (@Version) to prevent concurrent worker corruption.
 */
@Entity
@Table(name = "document_processing_state")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class DocumentProcessingState {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "document_id", nullable = false)
    private UUID documentId;

    @Column(name = "shipment_id")
    private UUID shipmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_step", nullable = false, length = 50)
    @Builder.Default
    private ProcessingStep currentStep = ProcessingStep.UPLOADED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    @Builder.Default
    private ProcessingStatus status = ProcessingStatus.PROCESSING;

    @Column(name = "extracted_data", columnDefinition = "TEXT")
    @Builder.Default
    private String extractedData = "{}";

    @Column(name = "confidence_score", precision = 5, scale = 2)
    private BigDecimal confidenceScore;

    @Column(name = "original_file_url")
    private String originalFileUrl;

    @Column(name = "generated_file_url")
    private String generatedFileUrl;

    @Column(name = "error_message")
    private String errorMessage;

    @Column(name = "retry_count")
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "last_error_step", length = 50)
    private String lastErrorStep;

    /** Optimistic locking — prevents concurrent worker corruption */
    @Version
    @Column(nullable = false)
    @Builder.Default
    private Integer version = 0;

    @Column(name = "started_at")
    @Builder.Default
    private Instant startedAt = Instant.now();

    @Column(name = "updated_at")
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @Column(name = "completed_at")
    private Instant completedAt;

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
