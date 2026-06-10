-- ============================================================
-- ForwardOS — V5: Additional Dev Seed Data (Dev profile only)
-- Inserts a second test tenant, an admin user, and sample
-- documents for integration testing and UI development.
-- All UUIDs are deterministic so tests can reference them.
-- ============================================================

-- ---- Test Tenant ----
-- Separate from the demo-freight tenant created in V2.
INSERT INTO tenants (id, name, slug, tier)
VALUES (
    'cccccccc-dddd-eeee-ffff-000000000001',
    'Test Tenant Inc.',
    'test-tenant',
    'STARTER'
) ON CONFLICT (slug) DO NOTHING;

-- ---- Test Admin User ----
-- Password: admin123 — BCrypt hash (cost 10)
INSERT INTO users (id, tenant_id, email, password_hash, role, first_name, last_name)
VALUES (
    'cccccccc-dddd-eeee-ffff-000000000002',
    'cccccccc-dddd-eeee-ffff-000000000001',
    'admin@test.com',
    '$2a$10$92IXUNpkjO0rOQ5byMi.Ye4oKoEa3Ro9llC/.og/at2uheWG/igi.',
    'ADMIN',
    'Test',
    'Admin'
) ON CONFLICT (tenant_id, email) DO NOTHING;

-- ---- Test Shipment ----
INSERT INTO shipments (id, tenant_id, reference_no, origin, destination, carrier, status)
VALUES (
    'cccccccc-dddd-eeee-ffff-000000000010',
    'cccccccc-dddd-eeee-ffff-000000000001',
    'TEST-SHP-001',
    'Hamburg, DE',
    'New York, US',
    'MSC',
    'DRAFT'
) ON CONFLICT (tenant_id, reference_no) DO NOTHING;

-- ---- Test Documents ----
INSERT INTO documents (id, tenant_id, shipment_id, doc_type, status, original_filename, content_type)
VALUES
    (
        'cccccccc-dddd-eeee-ffff-000000000020',
        'cccccccc-dddd-eeee-ffff-000000000001',
        'cccccccc-dddd-eeee-ffff-000000000010',
        'BILL_OF_LADING',
        'RECEIVED',
        'test_bl_001.pdf',
        'application/pdf'
    ),
    (
        'cccccccc-dddd-eeee-ffff-000000000021',
        'cccccccc-dddd-eeee-ffff-000000000001',
        'cccccccc-dddd-eeee-ffff-000000000010',
        'COMMERCIAL_INVOICE',
        'RECEIVED',
        'test_invoice_001.pdf',
        'application/pdf'
    ),
    (
        'cccccccc-dddd-eeee-ffff-000000000022',
        'cccccccc-dddd-eeee-ffff-000000000001',
        'cccccccc-dddd-eeee-ffff-000000000010',
        'PACKING_LIST',
        'RECEIVED',
        'test_packing_list_001.pdf',
        'application/pdf'
    )
ON CONFLICT DO NOTHING;

-- ---- Test Document Processing States ----
INSERT INTO document_processing_state
    (tenant_id, document_id, shipment_id, current_step, status, extracted_data, confidence_score)
VALUES
    (
        'cccccccc-dddd-eeee-ffff-000000000001',
        'cccccccc-dddd-eeee-ffff-000000000020',
        'cccccccc-dddd-eeee-ffff-000000000010',
        'COMPLETED',
        'COMPLETED',
        '{"shipper":"Test Shipper GmbH","consignee":"Test Consignee LLC","port_of_loading":"Hamburg","port_of_discharge":"New York","bill_of_lading_no":"BL-TEST-001"}',
        87.50
    ),
    (
        'cccccccc-dddd-eeee-ffff-000000000001',
        'cccccccc-dddd-eeee-ffff-000000000021',
        'cccccccc-dddd-eeee-ffff-000000000010',
        'NEEDS_REVIEW',
        'NEEDS_REVIEW',
        '{"shipper":"Test Shipper GmbH","invoice_no":"INV-TEST-001","total_value":"12500.00","currency":"USD"}',
        62.00
    ),
    (
        'cccccccc-dddd-eeee-ffff-000000000001',
        'cccccccc-dddd-eeee-ffff-000000000022',
        'cccccccc-dddd-eeee-ffff-000000000010',
        'UPLOADED',
        'PROCESSING',
        '{}',
        NULL
    )
ON CONFLICT DO NOTHING;
