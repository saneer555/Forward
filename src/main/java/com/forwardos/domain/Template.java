package com.forwardos.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "templates")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class Template {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id")
    private UUID tenantId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, length = 100)
    private String lane;

    @Column(nullable = false, length = 100)
    private String carrier;

    @Column(name = "doc_type", nullable = false, length = 50)
    private String docType;

    @Column(name = "jasper_template", nullable = false, columnDefinition = "TEXT")
    private String jasperTemplate;

    @Column(columnDefinition = "TEXT")
    @Builder.Default
    private String rules = "{}";

    @Column(name = "is_global")
    @Builder.Default
    private Boolean isGlobal = false;

    @Column(name = "is_custom")
    @Builder.Default
    private Boolean isCustom = false;

    @Column(name = "created_at")
    @Builder.Default
    private Instant createdAt = Instant.now();
}
