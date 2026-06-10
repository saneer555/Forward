package com.forwardos.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "shipments", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"tenant_id", "reference_no"})
})
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class Shipment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    @Column(name = "reference_no", nullable = false, length = 100)
    private String referenceNo;

    @Column(nullable = false, length = 100)
    private String origin;

    @Column(nullable = false, length = 100)
    private String destination;

    @Column(length = 100)
    private String carrier;

    @Column(length = 50)
    @Builder.Default
    private String status = "DRAFT";

    @Column(columnDefinition = "TEXT")
    @Builder.Default
    private String metadata = "{}";

    @Column(name = "shipper_name", length = 200)
    private String shipperName;

    @Column(name = "consignee_name", length = 200)
    private String consigneeName;

    @Column(name = "vessel_name", length = 200)
    private String vesselName;

    @Column(name = "voyage_no", length = 100)
    private String voyageNo;
    @Column(name = "created_at")
    @Builder.Default
    private Instant createdAt = Instant.now();
}
