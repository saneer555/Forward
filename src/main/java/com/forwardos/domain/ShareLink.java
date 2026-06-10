package com.forwardos.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "share_links")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class ShareLink {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "shipment_id")
    private UUID shipmentId;

    @Column(name = "document_id")
    private UUID documentId;

    @Column(unique = true, nullable = false)
    private String token;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "view_count")
    @Builder.Default
    private Integer viewCount = 0;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at")
    @Builder.Default
    private Instant createdAt = Instant.now();
}
