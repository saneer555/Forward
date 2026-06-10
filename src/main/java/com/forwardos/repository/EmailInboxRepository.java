package com.forwardos.repository;

import com.forwardos.domain.EmailInbox;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface EmailInboxRepository extends JpaRepository<EmailInbox, UUID> {
    List<EmailInbox> findByIsActiveTrueOrderByCreatedAtAsc();
    List<EmailInbox> findByTenantIdOrderByCreatedAtAsc(UUID tenantId);
    long countByTenantId(UUID tenantId);
}
