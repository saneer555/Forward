-- Analytics daily aggregation table
CREATE TABLE IF NOT EXISTS analytics_daily (
    id UUID PRIMARY KEY DEFAULT RANDOM_UUID(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    date DATE NOT NULL,
    documents_processed INT DEFAULT 0,
    documents_failed INT DEFAULT 0,
    documents_needs_review INT DEFAULT 0,
    avg_confidence_score DECIMAL(5,2),
    avg_processing_time_seconds DECIMAL(10,2),
    total_pages_ocr INT DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(tenant_id, date)
);
CREATE INDEX IF NOT EXISTS idx_analytics_tenant_date ON analytics_daily(tenant_id, date);
