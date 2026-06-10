package com.forwardos.repository;

import com.forwardos.domain.AnalyticsDaily;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AnalyticsDailyRepository extends JpaRepository<AnalyticsDaily, UUID> {
    List<AnalyticsDaily> findByTenantIdAndDateBetweenOrderByDateAsc(UUID tenantId, LocalDate start, LocalDate end);
    Optional<AnalyticsDaily> findByTenantIdAndDate(UUID tenantId, LocalDate date);
    List<AnalyticsDaily> findByTenantIdOrderByDateDesc(UUID tenantId);

    @Query("SELECT COUNT(a) FROM AnalyticsDaily a WHERE a.tenantId = :tenantId")
    long countByTenantId(UUID tenantId);

    @Query("SELECT COALESCE(SUM(a.documentsProcessed), 0) FROM AnalyticsDaily a " +
           "WHERE a.tenantId = :tenantId AND a.date >= :start AND a.date <= :end")
    Long sumProcessedByTenantIdAndDateRange(UUID tenantId, LocalDate start, LocalDate end);
}
