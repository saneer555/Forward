package com.forwardos.repository;

import com.forwardos.domain.Shipment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ShipmentRepository extends JpaRepository<Shipment, UUID> {

    List<Shipment> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    Optional<Shipment> findByTenantIdAndReferenceNo(UUID tenantId, String referenceNo);
}
