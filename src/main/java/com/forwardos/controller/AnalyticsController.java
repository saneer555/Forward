package com.forwardos.controller;

import com.forwardos.domain.AnalyticsDaily;
import com.forwardos.domain.Tenant;
import com.forwardos.domain.enums.TenantTier;
import com.forwardos.repository.AnalyticsDailyRepository;
import com.forwardos.repository.TenantRepository;
import com.forwardos.security.TenantContext;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsDailyRepository analyticsDailyRepository;
    private final TenantRepository tenantRepository;

    public AnalyticsController(AnalyticsDailyRepository analyticsDailyRepository,
                               TenantRepository tenantRepository) {
        this.analyticsDailyRepository = analyticsDailyRepository;
        this.tenantRepository = tenantRepository;
    }

    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getSummary() {
        UUID tenantId = TenantContext.requireCurrentTenant();
        Tenant tenant = tenantRepository.findById(tenantId).orElseThrow();
        
        long totalProcessed = analyticsDailyRepository.countByTenantId(tenantId);
        int limit = getMonthlyLimit(tenant.getTier());
        boolean warning = false;
        
        if (limit > 0 && totalProcessed >= (limit * 0.8)) {
            warning = true;
        }

        return ResponseEntity.ok(Map.of(
                "totalProcessed", totalProcessed,
                "tierLimit", limit,
                "tierLimitWarning", warning
        ));
    }

    @GetMapping("/daily")
    public ResponseEntity<List<AnalyticsDaily>> getDaily() {
        UUID tenantId = TenantContext.requireCurrentTenant();
        return ResponseEntity.ok(analyticsDailyRepository.findByTenantIdOrderByDateDesc(tenantId));
    }

    private int getMonthlyLimit(TenantTier tier) {
        return switch (tier) {
            case STARTER -> 100;
            case GROWTH -> 1000;
            case ENTERPRISE -> -1; // Unlimited
        };
    }
}
