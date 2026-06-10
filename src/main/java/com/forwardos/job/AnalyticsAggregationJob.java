package com.forwardos.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AnalyticsAggregationJob {

    private static final Logger log = LoggerFactory.getLogger(AnalyticsAggregationJob.class);

    private final JdbcTemplate jdbcTemplate;

    public AnalyticsAggregationJob(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Scheduled(cron = "0 0 2 * * ?", zone = "UTC")
    public void aggregateDailyAnalytics() {
        log.info("[ANALYTICS] Starting nightly analytics aggregation job...");

        // Simple aggregation using pure JPA/JDBC. Note: query syntax handles H2 and Postgres.
        String sql = """
            INSERT INTO analytics_daily (
                tenant_id, date, documents_processed, documents_failed,
                documents_needs_review, avg_confidence_score, total_pages_ocr
            )
            SELECT
                d.tenant_id,
                CAST(d.created_at AS DATE) as date,
                COUNT(CASE WHEN d.status = 'COMPLETED' THEN 1 END) as documents_processed,
                COUNT(CASE WHEN d.status = 'FAILED' THEN 1 END) as documents_failed,
                COUNT(CASE WHEN d.status = 'NEEDS_REVIEW' THEN 1 END) as documents_needs_review,
                AVG(dps.confidence_score) as avg_confidence_score,
                0 as total_pages_ocr
            FROM documents d
            LEFT JOIN document_processing_state dps ON d.id = dps.document_id
            WHERE CAST(d.created_at AS DATE) = CURRENT_DATE - 1
            GROUP BY d.tenant_id, CAST(d.created_at AS DATE)
            ON CONFLICT (tenant_id, date) DO UPDATE SET
                documents_processed = EXCLUDED.documents_processed,
                documents_failed = EXCLUDED.documents_failed,
                documents_needs_review = EXCLUDED.documents_needs_review,
                avg_confidence_score = EXCLUDED.avg_confidence_score,
                total_pages_ocr = EXCLUDED.total_pages_ocr
        """;

        try {
            int rows = jdbcTemplate.update(sql);
            log.info("[ANALYTICS] Aggregated metrics for {} tenants", rows);
        } catch (Exception e) {
            log.error("[ANALYTICS] Aggregation failed: {}", e.getMessage());
        }
    }
}
