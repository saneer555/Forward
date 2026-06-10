package com.forwardos.security;

import java.util.UUID;

/**
 * Thread-local tenant context for multi-tenant isolation.
 * Set by JwtAuthenticationFilter on every authenticated request.
 * CRITICAL: Always clear after request completes (see afterCompletion in TenantInterceptor).
 */
public final class TenantContext {

    private static final ThreadLocal<UUID> currentTenant = new ThreadLocal<>();

    private TenantContext() {}

    public static void setCurrentTenant(UUID tenantId) {
        currentTenant.set(tenantId);
    }

    public static UUID getCurrentTenant() {
        return currentTenant.get();
    }

    public static UUID requireCurrentTenant() {
        UUID tenantId = currentTenant.get();
        if (tenantId == null) {
            throw new IllegalStateException("No tenant context set. Are you in an authenticated request?");
        }
        return tenantId;
    }

    public static void clear() {
        currentTenant.remove();
    }
}
