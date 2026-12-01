ALTER TABLE store_invites
    ADD COLUMN IF NOT EXISTS position_id UUID REFERENCES store_positions(id) ON DELETE SET NULL;
