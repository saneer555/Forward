package com.forwardos.controller;

import com.forwardos.domain.ShareLink;
import com.forwardos.repository.ShareLinkRepository;
import com.forwardos.security.TenantContext;
import com.forwardos.service.ShareLinkService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/share-links")
@PreAuthorize("hasRole('OPERATOR')")
public class ShareLinkController {

    private final ShareLinkService shareLinkService;
    private final ShareLinkRepository shareLinkRepository;

    public ShareLinkController(ShareLinkService shareLinkService, ShareLinkRepository shareLinkRepository) {
        this.shareLinkService = shareLinkService;
        this.shareLinkRepository = shareLinkRepository;
    }

    @GetMapping
    public ResponseEntity<List<ShareLink>> getShareLinks() {
        UUID tenantId = TenantContext.requireCurrentTenant();
        return ResponseEntity.ok(shareLinkRepository.findByTenantIdOrderByCreatedAtDesc(tenantId));
    }

    @PostMapping
    public ResponseEntity<ShareLink> createShareLink(@RequestBody ShareLinkRequest request) {
        UUID tenantId = TenantContext.requireCurrentTenant();
        ShareLink link = shareLinkService.createShareLink(tenantId, request.documentId(), request.expiresAt());
        return ResponseEntity.ok(link);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteShareLink(@PathVariable UUID id) {
        UUID tenantId = TenantContext.requireCurrentTenant();

        var shareLink = shareLinkRepository.findById(id);
        if (shareLink.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        // Verify tenant owns this share link
        if (!shareLink.get().getTenantId().equals(tenantId)) {
            return ResponseEntity.status(403).build();
        }

        shareLinkRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    public record ShareLinkRequest(UUID documentId, Instant expiresAt) {}
}
