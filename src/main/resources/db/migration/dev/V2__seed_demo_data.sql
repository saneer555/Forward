-- ============================================================
-- ForwardOS — Demo Seed Data (Dev only)
-- ============================================================

-- Demo tenant
INSERT INTO tenants (id, name, slug, tier) VALUES
    ('a1b2c3d4-e5f6-7890-abcd-ef1234567890', 'Demo Freight Co.', 'demo-freight', 'STARTER');

-- Demo user (password: demo123 — BCrypt hash)
INSERT INTO users (id, tenant_id, email, password_hash, role, first_name, last_name) VALUES
    ('f1e2d3c4-b5a6-7890-abcd-ef1234567890',
     'a1b2c3d4-e5f6-7890-abcd-ef1234567890',
     'demo@forwardos.com',
     '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
     'ADMIN', 'Demo', 'User');

-- Demo shipment
INSERT INTO shipments (id, tenant_id, reference_no, origin, destination, carrier, status) VALUES
    ('11111111-2222-3333-4444-555555555555',
     'a1b2c3d4-e5f6-7890-abcd-ef1234567890',
     'SHP-2026-001', 'Shanghai, CN', 'Los Angeles, US', 'COSCO', 'DRAFT');

-- Sample global templates
INSERT INTO templates (id, tenant_id, name, lane, carrier, doc_type, jasper_template, is_global) VALUES
    ('aaaa1111-bbbb-cccc-dddd-eeee11111111', NULL,
     'B/L — Asia-Americas — COSCO', 'ASIA_AMERICAS', 'COSCO', 'BILL_OF_LADING',
     'templates/bl_asia_americas_cosco.jrxml', TRUE),
    ('aaaa2222-bbbb-cccc-dddd-eeee22222222', NULL,
     'Commercial Invoice — Asia-Americas — Generic', 'ASIA_AMERICAS', 'GENERIC', 'COMMERCIAL_INVOICE',
     'templates/ci_asia_americas_generic.jrxml', TRUE),
    ('aaaa3333-bbbb-cccc-dddd-eeee33333333', NULL,
     'Packing List — Asia-Americas — Generic', 'ASIA_AMERICAS', 'GENERIC', 'PACKING_LIST',
     'templates/pl_asia_americas_generic.jrxml', TRUE),
    ('aaaa4444-bbbb-cccc-dddd-eeee44444444', NULL,
     'B/L — Europe-Americas — MSC', 'EUROPE_AMERICAS', 'MSC', 'BILL_OF_LADING',
     'templates/bl_europe_americas_msc.jrxml', TRUE);
