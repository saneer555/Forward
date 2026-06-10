package com.forwardos.config;

import com.forwardos.security.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.UUID;

/**
 * Sets PostgreSQL RLS session variable for tenant isolation.
 * Only active in prod profile (PostgreSQL supports SET LOCAL for RLS).
 */
@Component
@Profile("prod")
public class TenantRlsInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(TenantRlsInterceptor.class);

    private final JdbcTemplate jdbcTemplate;

    public TenantRlsInterceptor(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        UUID tenantId = TenantContext.getCurrentTenant();
        if (tenantId != null) {
            jdbcTemplate.execute("SET LOCAL app.current_tenant_id = '" + tenantId + "'");
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                 Object handler, Exception ex) {
        UUID tenantId = TenantContext.getCurrentTenant();
        if (tenantId != null) {
            try {
                jdbcTemplate.execute("RESET app.current_tenant_id");
            } catch (Exception e) {
                log.warn("Failed to reset tenant RLS context: {}", e.getMessage());
            }
        }
    }
}
