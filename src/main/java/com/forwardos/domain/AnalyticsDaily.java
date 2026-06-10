package com.forwardos.domain;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "analytics_daily",
       uniqueConstraints = @UniqueConstraint(columnNames = {"tenant_id", "date"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AnalyticsDaily {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "date", nullable = false)
    private LocalDate date;

    @Column(name = "documents_processed")
    @Builder.Default
    private Integer documentsProcessed = 0;

    @Column(name = "documents_failed")
    @Builder.Default
    private Integer documentsFailed = 0;

    @Column(name = "documents_needs_review")
    @Builder.Default
    private Integer documentsNeedsReview = 0;

    @Column(name = "avg_confidence_score", precision = 5, scale = 2)
    private BigDecimal avgConfidenceScore;

    @Column(name = "avg_processing_time_seconds", precision = 10, scale = 2)
    private BigDecimal avgProcessingTimeSeconds;

    @Column(name = "total_pages_ocr")
    @Builder.Default
    private Integer totalPagesOcr = 0;

    @Column(name = "created_at")
    @Builder.Default
    private Instant createdAt = Instant.now();
}
