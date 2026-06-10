package com.forwardos.repository;

import com.forwardos.domain.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface DocumentRepository extends JpaRepository<Document, UUID> {

    List<Document> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    List<Document> findByShipmentIdOrderByCreatedAtDesc(UUID shipmentId);

    long countByTenantId(UUID tenantId);

    long countByShipmentId(UUID shipmentId);
}
