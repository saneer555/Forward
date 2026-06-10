package com.forwardos.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "email_inboxes")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EmailInbox {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private UUID tenantId;

    @Column(name = "email_address", nullable = false)
    private String emailAddress;

    @Column(name = "display_name")
    private String displayName;

    @Column(name = "imap_host")
    private String imapHost;

    @Column(name = "imap_port")
    @Builder.Default
    private Integer imapPort = 993;

    @Column(name = "imap_username")
    private String imapUsername;

    @Column(name = "imap_password_encrypted")
    private String imapPasswordEncrypted;

    @Column(name = "last_poll")
    private Instant lastPoll;

    @Column(name = "is_active")
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "created_at")
    @Builder.Default
    private Instant createdAt = Instant.now();
}
