package com.forwardos.repository;

import com.forwardos.domain.EmailIngestionLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.UUID;

@Repository
public interface EmailIngestionLogRepository extends JpaRepository<EmailIngestionLog, UUID> {
    boolean existsByInboxIdAndMessageId(UUID inboxId, String messageId);
}
