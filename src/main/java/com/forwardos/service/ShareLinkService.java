package com.forwardos.service;

import com.forwardos.domain.DocumentProcessingState;
import com.forwardos.domain.ShareLink;
import com.forwardos.domain.Tenant;
import com.forwardos.domain.enums.TenantTier;
import com.forwardos.orchestrator.DocumentStateService;
import com.forwardos.repository.ShareLinkRepository;
import com.forwardos.repository.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

@Service
public class ShareLinkService {

    private final ShareLinkRepository shareLinkRepository;
    private final TenantRepository tenantRepository;
    private final DocumentStateService stateService;
    private final SecureRandom secureRandom = new SecureRandom();

    public ShareLinkService(ShareLinkRepository shareLinkRepository,
                            TenantRepository tenantRepository,
                            DocumentStateService stateService) {
        this.shareLinkRepository = shareLinkRepository;
        this.tenantRepository = tenantRepository;
        this.stateService = stateService;
    }

    @Transactional
    public ShareLink createShareLink(UUID tenantId, UUID documentId, Instant expiresAt) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalStateException("Tenant not found"));

        if (tenant.getTier() == TenantTier.STARTER) {
            Instant maxExpiry = Instant.now().plus(7, ChronoUnit.DAYS);
            if (expiresAt == null || expiresAt.isAfter(maxExpiry)) {
                expiresAt = maxExpiry;
            }
        }

        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);

        ShareLink link = ShareLink.builder()
                .tenantId(tenantId)
                .documentId(documentId)
                .token(token)
                .expiresAt(expiresAt)
                .viewCount(0)
                .build();

        return shareLinkRepository.save(link);
    }

    @Transactional
    public Optional<ShareLink> getAndIncrementView(String token) {
        return shareLinkRepository.findByToken(token).map(link -> {
            link.setViewCount(link.getViewCount() + 1);
            return shareLinkRepository.save(link);
        });
    }

    public DocumentProcessingState getDocumentState(UUID documentId) {
        return stateService.findByDocumentId(documentId)
                .orElseThrow(() -> new IllegalArgumentException("Document state not found"));
    }
}
