-- Dev: Additional seed templates (ensures all required templates exist)
INSERT INTO templates (id, tenant_id, name, lane, carrier, doc_type, jasper_template, is_global) 
VALUES 
    ('bbbb1111-cccc-dddd-eeee-ffff11111111', NULL, 'Generic B/L', 'GLOBAL', 'GENERIC', 'BILL_OF_LADING', 'DEFAULT_BL', TRUE),
    ('bbbb2222-cccc-dddd-eeee-ffff22222222', NULL, 'Generic Commercial Invoice', 'GLOBAL', 'GENERIC', 'COMMERCIAL_INVOICE', 'DEFAULT_CI', TRUE),
    ('bbbb3333-cccc-dddd-eeee-ffff33333333', NULL, 'Generic Packing List', 'GLOBAL', 'GENERIC', 'PACKING_LIST', 'DEFAULT_PL', TRUE)
ON CONFLICT DO NOTHING;
