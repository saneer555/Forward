package com.forwardos.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "email_ingestion_logs",
       uniqueConstraints = @UniqueConstraint(columnNames = {"inbox_id", "message_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmailIngestionLog {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "inbox_id")
    private UUID inboxId;

    @Column(name = "message_id", nullable = false, length = 500)
    private String messageId;

    @Column(name = "subject")
    private String subject;

    @Column(name = "sender")
    private String sender;

    @Column(name = "attachments_count")
    @Builder.Default
    private Integer attachmentsCount = 0;

    @Column(name = "documents_created")
    @Builder.Default
    private Integer documentsCreated = 0;

    @Column(name = "matched_shipment_id")
    private UUID matchedShipmentId;

    @Column(name = "status", length = 50)
    @Builder.Default
    private String status = "PROCESSED";

    @Column(name = "error_message")
    private String errorMessage;

    @Column(name = "created_at")
    @Builder.Default
    private Instant createdAt = Instant.now();
}
