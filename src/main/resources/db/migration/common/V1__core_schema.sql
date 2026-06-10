-- ============================================================
-- ForwardOS v3.1-FINAL-CORRECTED — Core Schema
-- Common migration (H2-compatible + PostgreSQL)
-- ============================================================

-- 1. TENANTS
CREATE TABLE tenants (
    id UUID PRIMARY KEY DEFAULT RANDOM_UUID(),
    name VARCHAR(255) NOT NULL,
    slug VARCHAR(100) UNIQUE NOT NULL,
    tier VARCHAR(50) DEFAULT 'STARTER',
    stripe_customer_id VARCHAR(255),
    stripe_subscription_id VARCHAR(255),
    settings TEXT DEFAULT '{}',
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_tenants_slug ON tenants(slug);

-- 2. USERS
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT RANDOM_UUID(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL DEFAULT 'OPERATOR',
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    last_login TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(tenant_id, email)
);
CREATE INDEX idx_users_tenant ON users(tenant_id);

-- 3. SHIPMENTS
CREATE TABLE shipments (
    id UUID PRIMARY KEY DEFAULT RANDOM_UUID(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    reference_no VARCHAR(100) NOT NULL,
    origin VARCHAR(100) NOT NULL,
    destination VARCHAR(100) NOT NULL,
    carrier VARCHAR(100),
    status VARCHAR(50) DEFAULT 'DRAFT',
    metadata TEXT DEFAULT '{}',
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(tenant_id, reference_no)
);
CREATE INDEX idx_shipments_tenant ON shipments(tenant_id);
CREATE INDEX idx_shipments_reference ON shipments(reference_no);

-- 4. DOCUMENTS
CREATE TABLE documents (
    id UUID PRIMARY KEY DEFAULT RANDOM_UUID(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    shipment_id UUID REFERENCES shipments(id) ON DELETE SET NULL,
    doc_type VARCHAR(50) NOT NULL,
    status VARCHAR(50) DEFAULT 'RECEIVED',
    original_filename VARCHAR(255),
    storage_path VARCHAR(500),
    file_size BIGINT,
    content_type VARCHAR(100),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_documents_tenant ON documents(tenant_id);
CREATE INDEX idx_documents_shipment ON documents(shipment_id);

-- 5. DOCUMENT PROCESSING STATE (One-Table Orchestrator — CORRECTED)
CREATE TABLE document_processing_state (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    document_id UUID NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
    shipment_id UUID REFERENCES shipments(id) ON DELETE SET NULL,
    current_step VARCHAR(50) NOT NULL DEFAULT 'UPLOADED',
    status VARCHAR(50) NOT NULL DEFAULT 'PROCESSING',
    extracted_data TEXT DEFAULT '{}',
    confidence_score DECIMAL(5,2),
    original_file_url TEXT,
    generated_file_url TEXT,
    error_message TEXT,
    retry_count INT DEFAULT 0,
    last_error_step VARCHAR(50),
    version INT DEFAULT 0,
    started_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT chk_dps_status CHECK (
        status IN ('PROCESSING', 'NEEDS_REVIEW', 'COMPLETED', 'FAILED')
    ),
    CONSTRAINT chk_dps_step CHECK (
        current_step IN ('UPLOADED', 'OCR', 'EXTRACTION', 'TEMPLATE_MATCHING',
            'DOCUMENT_GENERATION', 'COMPLETED', 'FAILED')
    )
);
CREATE INDEX idx_dps_tenant ON document_processing_state(tenant_id);
CREATE INDEX idx_dps_document ON document_processing_state(document_id);
CREATE INDEX idx_dps_status_step ON document_processing_state(status, current_step);
CREATE INDEX idx_dps_shipment ON document_processing_state(shipment_id);

-- 6. EMAIL INBOXES
CREATE TABLE email_inboxes (
    id UUID PRIMARY KEY DEFAULT RANDOM_UUID(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    email_address VARCHAR(255) NOT NULL,
    display_name VARCHAR(255),
    imap_host VARCHAR(255),
    imap_port INT DEFAULT 993,
    imap_username VARCHAR(255),
    imap_password_encrypted TEXT,
    last_poll TIMESTAMP WITH TIME ZONE,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_email_inboxes_tenant ON email_inboxes(tenant_id);

-- 7. EMAIL INGESTION LOGS (CORRECTED: deduplication via message_id)
CREATE TABLE email_ingestion_logs (
    id UUID PRIMARY KEY DEFAULT RANDOM_UUID(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    inbox_id UUID REFERENCES email_inboxes(id),
    message_id VARCHAR(500) NOT NULL,
    subject TEXT,
    sender VARCHAR(255),
    attachments_count INT DEFAULT 0,
    documents_created INT DEFAULT 0,
    matched_shipment_id UUID,
    status VARCHAR(50) DEFAULT 'PROCESSED',
    error_message TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(inbox_id, message_id)
);
CREATE INDEX idx_email_logs_message ON email_ingestion_logs(inbox_id, message_id);

-- 8. SHARE LINKS
CREATE TABLE share_links (
    id UUID PRIMARY KEY DEFAULT RANDOM_UUID(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    shipment_id UUID REFERENCES shipments(id) ON DELETE CASCADE,
    document_id UUID REFERENCES documents(id) ON DELETE CASCADE,
    token VARCHAR(255) UNIQUE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE,
    view_count INT DEFAULT 0,
    created_by UUID REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_share_links_token ON share_links(token);

-- 9. TEMPLATES
CREATE TABLE templates (
    id UUID PRIMARY KEY DEFAULT RANDOM_UUID(),
    tenant_id UUID REFERENCES tenants(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    lane VARCHAR(100) NOT NULL,
    carrier VARCHAR(100) NOT NULL,
    doc_type VARCHAR(50) NOT NULL,
    jasper_template TEXT NOT NULL,
    rules TEXT DEFAULT '{}',
    is_global BOOLEAN DEFAULT FALSE,
    is_custom BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_templates_lane ON templates(lane, carrier, doc_type);
CREATE INDEX idx_templates_tenant ON templates(tenant_id);

-- 10. AUDIT LOGS
CREATE TABLE audit_logs (
    id UUID PRIMARY KEY DEFAULT RANDOM_UUID(),
    tenant_id UUID NOT NULL REFERENCES tenants(id) ON DELETE CASCADE,
    user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    action VARCHAR(100) NOT NULL,
    entity_type VARCHAR(100) NOT NULL,
    entity_id UUID,
    changes TEXT DEFAULT '{}',
    ip_address VARCHAR(45),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_audit_logs_tenant ON audit_logs(tenant_id);
