package com.forwardos.repository;

import com.forwardos.domain.Shipment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ShipmentRepository extends JpaRepository<Shipment, UUID> { // Navigate into the Tenant relation's id property. Use underscore to clearly separate property path.
    List<Shipment> findByTenant_IdOrderByCreatedAtDesc(UUID tenantId);

    Optional<Shipment> findByTenant_IdAndReferenceNo(UUID tenantId, String referenceNo);
}
