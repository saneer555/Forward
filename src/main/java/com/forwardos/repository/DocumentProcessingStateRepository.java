package com.forwardos.repository;

import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.domain.enums.ProcessingStatus;
import com.forwardos.domain.enums.ProcessingStep;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DocumentProcessingStateRepository extends JpaRepository<DocumentProcessingState, Long> {

    Optional<DocumentProcessingState> findByDocumentId(UUID documentId);

    List<DocumentProcessingState> findByTenantIdOrderByStartedAtDesc(UUID tenantId);

    List<DocumentProcessingState> findByStatusAndCurrentStep(ProcessingStatus status, ProcessingStep step);

    long countByTenantIdAndStatus(UUID tenantId, ProcessingStatus status);

    @Query("SELECT AVG(d.confidenceScore) FROM DocumentProcessingState d WHERE d.tenantId = :tenantId")
    Double avgConfidenceByTenantId(UUID tenantId);
}
