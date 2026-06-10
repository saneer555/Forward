package com.forwardos.controller;

import com.forwardos.domain.Shipment;
import com.forwardos.repository.DocumentRepository;
import com.forwardos.repository.ShipmentRepository;
import com.forwardos.repository.TenantRepository;
import com.forwardos.security.TenantContext;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/shipments")
public class ShipmentController {

    private final ShipmentRepository shipmentRepository;
    private final DocumentRepository documentRepository;
    private final TenantRepository tenantRepository;

    public ShipmentController(ShipmentRepository shipmentRepository,
                              DocumentRepository documentRepository,
                              TenantRepository tenantRepository) {
        this.shipmentRepository = shipmentRepository;
        this.documentRepository = documentRepository;
        this.tenantRepository = tenantRepository;
    }

    @GetMapping
    public ResponseEntity<List<ShipmentDto>> getShipments() {
        UUID tenantId = TenantContext.requireCurrentTenant();
        List<Shipment> shipments = shipmentRepository.findByTenant_IdOrderByCreatedAtDesc(tenantId);

        List<ShipmentDto> dtos = shipments.stream().map(shipment -> {
            long count = documentRepository.countByShipmentId(shipment.getId());
            return new ShipmentDto(shipment, count);
        }).collect(Collectors.toList());

        return ResponseEntity.ok(dtos);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ShipmentDto> getShipment(@PathVariable UUID id) {
        return shipmentRepository.findById(id).map(shipment -> {
            long count = documentRepository.countByShipmentId(shipment.getId());
            return ResponseEntity.ok(new ShipmentDto(shipment, count));
        }).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<?> createShipment(@RequestBody ShipmentRequest req) {
        UUID tenantId = TenantContext.requireCurrentTenant();
        
        if (req.referenceNo() != null && !req.referenceNo().isBlank()) {
            if (shipmentRepository.findByTenant_IdAndReferenceNo(tenantId, req.referenceNo()).isPresent()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Reference number must be unique per tenant"));
            }
        }

        Shipment shipment = Shipment.builder()
                // set a reference to the existing Tenant to avoid loading it fully
                .tenant(tenantRepository.getReferenceById(tenantId))
                .referenceNo(req.referenceNo())
                .status(req.status() != null ? req.status() : "CREATED")
                .shipperName(req.shipperName())
                .consigneeName(req.consigneeName())
                .origin(req.origin())
                .destination(req.destination())
                .vesselName(req.vesselName())
                .voyageNo(req.voyageNo())
                .build();

        Shipment saved = shipmentRepository.save(shipment);
        return ResponseEntity.ok(new ShipmentDto(saved, 0L));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<?> updateShipment(@PathVariable UUID id, @RequestBody ShipmentRequest req) {
        UUID tenantId = TenantContext.requireCurrentTenant();

        return shipmentRepository.findById(id).map(shipment -> {
            if (req.referenceNo() != null && !req.referenceNo().equals(shipment.getReferenceNo())) {
                if (shipmentRepository.findByTenant_IdAndReferenceNo(tenantId, req.referenceNo()).isPresent()) {
                    return ResponseEntity.badRequest().body(Map.of("error", "Reference number must be unique per tenant"));
                }
                shipment.setReferenceNo(req.referenceNo());
            }

            if (req.status() != null) shipment.setStatus(req.status());
            if (req.shipperName() != null) shipment.setShipperName(req.shipperName());
            if (req.consigneeName() != null) shipment.setConsigneeName(req.consigneeName());
            if (req.origin() != null) shipment.setOrigin(req.origin());
            if (req.destination() != null) shipment.setDestination(req.destination());
            if (req.vesselName() != null) shipment.setVesselName(req.vesselName());
            if (req.voyageNo() != null) shipment.setVoyageNo(req.voyageNo());

            Shipment saved = shipmentRepository.save(shipment);
            long count = documentRepository.countByShipmentId(saved.getId());
            return ResponseEntity.ok(new ShipmentDto(saved, count));
        }).orElse(ResponseEntity.notFound().build());
    }

    public record ShipmentRequest(
            String referenceNo,
            String status,
            String shipperName,
            String consigneeName,
            String origin,
            String destination,
            String vesselName,
            String voyageNo
    ) {}

    public record ShipmentDto(
            Shipment shipment,
            long documentCount
    ) {}
}
