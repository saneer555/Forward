-- ============================================================
-- ForwardOS — V4: Inbox Encryption
-- Common migration (H2-compatible + PostgreSQL)
--
-- The email_inboxes table (with imap_password_encrypted) and
-- email_ingestion_logs table were both created in V1__core_schema.sql.
-- This migration adds an inbox_name convenience column used by
-- the EmailInboxController and IMapPollerService, and documents
-- the AES-256-GCM encryption contract for imap_password_encrypted.
-- ============================================================

-- Add inbox_name column (display label distinct from email_address).
-- H2 2.x and PostgreSQL both support IF NOT EXISTS for ALTER TABLE ADD COLUMN.
ALTER TABLE email_inboxes ADD COLUMN IF NOT EXISTS inbox_name VARCHAR(255);

-- Back-fill inbox_name from display_name for any pre-existing rows.
UPDATE email_inboxes
SET inbox_name = display_name
WHERE inbox_name IS NULL
  AND display_name IS NOT NULL;
