package com.forwardos.controller;

import com.forwardos.domain.EmailInbox;
import com.forwardos.domain.Tenant;
import com.forwardos.domain.enums.TenantTier;
import com.forwardos.repository.EmailInboxRepository;
import com.forwardos.repository.TenantRepository;
import com.forwardos.security.TenantContext;
import com.forwardos.tier.TierLimitException;
import com.forwardos.util.EncryptionUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/inboxes")
@PreAuthorize("hasRole('ADMIN')")
public class EmailInboxController {

    private final EmailInboxRepository inboxRepository;
    private final TenantRepository tenantRepository;
    private final EncryptionUtil encryptionUtil;

    public EmailInboxController(EmailInboxRepository inboxRepository,
                                TenantRepository tenantRepository,
                                EncryptionUtil encryptionUtil) {
        this.inboxRepository = inboxRepository;
        this.tenantRepository = tenantRepository;
        this.encryptionUtil = encryptionUtil;
    }

    @GetMapping
    public ResponseEntity<List<EmailInbox>> getInboxes() {
        UUID tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(inboxRepository.findAll()); // Note: RLS applies isolation natively
    }

    @PostMapping
    public ResponseEntity<EmailInbox> createInbox(@RequestBody EmailInboxRequest request) {
        UUID tenantId = TenantContext.getCurrentTenant();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalStateException("Tenant not found"));

        // Enforce limits
        long currentCount = inboxRepository.count();
        if (tenant.getTier() == TenantTier.STARTER && currentCount >= 1) {
            throw new TierLimitException("Starter tier is limited to 1 email inbox.");
        }
        if (tenant.getTier() == TenantTier.GROWTH && currentCount >= 3) {
            throw new TierLimitException("Growth tier is limited to 3 email inboxes.");
        }

        EmailInbox inbox = EmailInbox.builder()
                .tenantId(tenantId)
                .emailAddress(request.emailAddress())
                .displayName(request.displayName())
                .imapHost(request.imapHost())
                .imapPort(request.imapPort() != null ? request.imapPort() : 993)
                .imapUsername(request.imapUsername())
                .imapPasswordEncrypted(encryptionUtil.encrypt(request.imapPassword()))
                .isActive(true)
                .build();

        return ResponseEntity.ok(inboxRepository.save(inbox));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteInbox(@PathVariable UUID id) {
        if (!inboxRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        inboxRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    public record EmailInboxRequest(
            String emailAddress,
            String displayName,
            String imapHost,
            Integer imapPort,
            String imapUsername,
            String imapPassword
    ) {}
}
