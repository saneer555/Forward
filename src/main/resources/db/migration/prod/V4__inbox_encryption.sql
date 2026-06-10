-- Ensure imap_password_encrypted column exists (idempotent)
-- Column already exists in V1 schema, this migration is a safety check
DO $$ BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM information_schema.columns 
    WHERE table_name='email_inboxes' AND column_name='imap_password_encrypted'
  ) THEN
    ALTER TABLE email_inboxes ADD COLUMN imap_password_encrypted TEXT;
  END IF;
END $$;
