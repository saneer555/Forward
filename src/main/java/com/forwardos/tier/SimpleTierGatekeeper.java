package com.forwardos.tier;

import com.forwardos.domain.Tenant;
import com.forwardos.domain.enums.TenantTier;
import com.forwardos.repository.DocumentRepository;
import com.forwardos.repository.TenantRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Hardcoded tier gatekeeper — Month 1 implementation from blueprint §3.4.
 * Will be migrated to database-driven tenant_tiers table when 10+ customers exist.
 */
@Component
public class SimpleTierGatekeeper {

    private final TenantRepository tenantRepo;
    private final DocumentRepository documentRepo;

    public SimpleTierGatekeeper(TenantRepository tenantRepo, DocumentRepository documentRepo) {
        this.tenantRepo = tenantRepo;
        this.documentRepo = documentRepo;
    }

    public void checkFeature(UUID tenantId, String feature) {
        TenantTier tier = getTenantTier(tenantId);
        boolean allowed = switch (feature) {
            case "email_ingestion" -> tier != TenantTier.STARTER; // Growth+
            case "customer_portal" -> tier != TenantTier.STARTER; // Growth+
            case "api_access" -> tier == TenantTier.ENTERPRISE || tier == TenantTier.GROWTH;
            case "custom_validation" -> tier == TenantTier.ENTERPRISE || tier == TenantTier.GROWTH;
            case "white_label" -> tier == TenantTier.ENTERPRISE;
            case "multi_step_approval" -> tier != TenantTier.STARTER;
            default -> true;
        };
        if (!allowed) {
            throw new TierLimitException("Upgrade required for feature: " + feature);
        }
    }

    public void checkDocLimit(UUID tenantId) {
        TenantTier tier = getTenantTier(tenantId);
        long count = documentRepo.countByTenantId(tenantId);
        int limit = switch (tier) {
            case STARTER -> 300;
            case GROWTH -> 1500;
            case ENTERPRISE -> Integer.MAX_VALUE;
        };
        if (count >= limit) {
            throw new TierLimitException(
                    "Document limit reached (" + limit + "). Upgrade your plan.");
        }
    }

    public int getBatchSize(UUID tenantId) {
        TenantTier tier = getTenantTier(tenantId);
        return switch (tier) {
            case STARTER -> 10;
            case GROWTH -> 50;
            case ENTERPRISE -> 500;
        };
    }

    private TenantTier getTenantTier(UUID tenantId) {
        Tenant tenant = tenantRepo.findById(tenantId)
                .orElseThrow(() -> new IllegalStateException("Tenant not found: " + tenantId));
        return tenant.getTier();
    }
}
