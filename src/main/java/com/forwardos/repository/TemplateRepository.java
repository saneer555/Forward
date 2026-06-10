package com.forwardos.repository;

import com.forwardos.domain.Template;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TemplateRepository extends JpaRepository<Template, UUID> {

    List<Template> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    List<Template> findByIsGlobalTrue();

    Optional<Template> findFirstByTenantIdAndLaneAndCarrierAndDocType(UUID tenantId, String lane, String carrier, String docType);

    Optional<Template> findFirstByIsGlobalTrueAndLaneAndCarrierAndDocType(String lane, String carrier, String docType);

    Optional<Template> findFirstByIsGlobalTrueAndDocType(String docType);

    Optional<Template> findFirstByIsGlobalTrueAndJasperTemplateStartingWith(String prefix);
}
