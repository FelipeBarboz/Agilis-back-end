ALTER TABLE services
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP;

CREATE INDEX IF NOT EXISTS idx_services_deleted_at ON services(deleted_at);
