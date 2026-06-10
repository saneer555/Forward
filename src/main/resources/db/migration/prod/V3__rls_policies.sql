-- ============================================================
-- ForwardOS — V3: Row-Level Security Policies (PostgreSQL only)
-- Enforces tenant isolation at the database level.
-- Two policy types per table:
--   1. tenant_isolation — restricts rows by app.current_tenant_id
--   2. service_bypass   — allows the service superuser role full access
--      (used for background jobs, migrations, and Flyway itself)
-- ============================================================

-- Enable RLS on all tenant-scoped tables
ALTER TABLE tenants ENABLE ROW LEVEL SECURITY;
ALTER TABLE users ENABLE ROW LEVEL SECURITY;
ALTER TABLE shipments ENABLE ROW LEVEL SECURITY;
ALTER TABLE documents ENABLE ROW LEVEL SECURITY;
ALTER TABLE document_processing_state ENABLE ROW LEVEL SECURITY;
ALTER TABLE email_inboxes ENABLE ROW LEVEL SECURITY;
ALTER TABLE email_ingestion_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE share_links ENABLE ROW LEVEL SECURITY;
ALTER TABLE templates ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE analytics_daily ENABLE ROW LEVEL SECURITY;

-- ---- Tenant isolation policies (application connection) ----
CREATE POLICY tenant_isolation ON tenants FOR ALL
    USING (id = current_setting('app.current_tenant_id', true)::UUID);

CREATE POLICY user_isolation ON users FOR ALL
    USING (tenant_id = current_setting('app.current_tenant_id', true)::UUID);

CREATE POLICY shipment_isolation ON shipments FOR ALL
    USING (tenant_id = current_setting('app.current_tenant_id', true)::UUID);

CREATE POLICY doc_isolation ON documents FOR ALL
    USING (tenant_id = current_setting('app.current_tenant_id', true)::UUID);

CREATE POLICY dps_isolation ON document_processing_state FOR ALL
    USING (tenant_id = current_setting('app.current_tenant_id', true)::UUID);

CREATE POLICY inbox_isolation ON email_inboxes FOR ALL
    USING (tenant_id = current_setting('app.current_tenant_id', true)::UUID);

CREATE POLICY email_log_isolation ON email_ingestion_logs FOR ALL
    USING (tenant_id = current_setting('app.current_tenant_id', true)::UUID);

CREATE POLICY share_isolation ON share_links FOR ALL
    USING (tenant_id = current_setting('app.current_tenant_id', true)::UUID);

-- Global templates are visible to all tenants; tenant templates are scoped.
CREATE POLICY template_isolation ON templates FOR ALL
    USING (tenant_id = current_setting('app.current_tenant_id', true)::UUID OR is_global = TRUE);

CREATE POLICY audit_isolation ON audit_logs FOR ALL
    USING (tenant_id = current_setting('app.current_tenant_id', true)::UUID);

CREATE POLICY analytics_isolation ON analytics_daily FOR ALL
    USING (tenant_id = current_setting('app.current_tenant_id', true)::UUID);

-- ---- Superuser bypass policies (service account / migrations) ----
-- These policies allow the database superuser (used by Flyway and background
-- maintenance jobs) to bypass RLS and operate on all rows.
-- The BYPASSRLS privilege on the service role is the preferred approach,
-- but creating a PERMISSIVE bypass policy ensures compatibility when the
-- service connects as the same DB user as the application.
CREATE POLICY service_bypass ON tenants FOR ALL TO PUBLIC
    USING (current_setting('app.bypass_rls', true) = 'on');

CREATE POLICY service_bypass ON users FOR ALL TO PUBLIC
    USING (current_setting('app.bypass_rls', true) = 'on');

CREATE POLICY service_bypass ON shipments FOR ALL TO PUBLIC
    USING (current_setting('app.bypass_rls', true) = 'on');

CREATE POLICY service_bypass ON documents FOR ALL TO PUBLIC
    USING (current_setting('app.bypass_rls', true) = 'on');

CREATE POLICY service_bypass ON document_processing_state FOR ALL TO PUBLIC
    USING (current_setting('app.bypass_rls', true) = 'on');

CREATE POLICY service_bypass ON email_inboxes FOR ALL TO PUBLIC
    USING (current_setting('app.bypass_rls', true) = 'on');

CREATE POLICY service_bypass ON email_ingestion_logs FOR ALL TO PUBLIC
    USING (current_setting('app.bypass_rls', true) = 'on');

CREATE POLICY service_bypass ON share_links FOR ALL TO PUBLIC
    USING (current_setting('app.bypass_rls', true) = 'on');

CREATE POLICY service_bypass ON templates FOR ALL TO PUBLIC
    USING (current_setting('app.bypass_rls', true) = 'on');

CREATE POLICY service_bypass ON audit_logs FOR ALL TO PUBLIC
    USING (current_setting('app.bypass_rls', true) = 'on');

CREATE POLICY service_bypass ON analytics_daily FOR ALL TO PUBLIC
    USING (current_setting('app.bypass_rls', true) = 'on');
