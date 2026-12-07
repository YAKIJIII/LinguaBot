-- Stage 4: additions to the original schema. Safe to reapply.
BEGIN;
CREATE TABLE IF NOT EXISTS access_tokens (
    token_hash char(64) PRIMARY KEY CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    expires_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CHECK (expires_at > created_at)
);
CREATE INDEX IF NOT EXISTS access_tokens_expiry_idx ON access_tokens(expires_at);
CREATE INDEX IF NOT EXISTS access_tokens_user_idx ON access_tokens(user_id);
INSERT INTO topics(language,title) VALUES
    ('en','Everyday life'), ('en','Travel'), ('en','Studies'),
    ('es','Vida cotidiana'), ('es','Viajes'), ('es','Estudios'),
    ('de','Alltag'), ('de','Reisen'), ('de','Studium')
ON CONFLICT (language,title) DO NOTHING;
COMMIT;
