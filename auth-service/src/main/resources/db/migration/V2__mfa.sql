-- Two-factor login is opt-in per user.
ALTER TABLE users ADD COLUMN mfa_enabled BOOLEAN NOT NULL DEFAULT FALSE;

-- One short-lived, single-use email code per login attempt. Only a hash of the code is stored.
CREATE TABLE mfa_challenges (
    id         UUID PRIMARY KEY,
    user_id    UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    code_hash  VARCHAR(100) NOT NULL,
    expires_at TIMESTAMPTZ  NOT NULL,
    attempts   INT          NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_mfa_challenges_user ON mfa_challenges (user_id);
CREATE INDEX idx_mfa_challenges_expires ON mfa_challenges (expires_at);
