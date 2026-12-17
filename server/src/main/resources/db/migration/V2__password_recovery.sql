CREATE TABLE password_recoveries (
    id UUID PRIMARY KEY,
    user_id BIGINT REFERENCES users(id),
    email_hash VARCHAR(64) NOT NULL,
    code_hash TEXT NOT NULL,
    reset_token_hash VARCHAR(64) UNIQUE,
    request_ip VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    reset_token_expires_at TIMESTAMPTZ,
    attempts INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    verified_at TIMESTAMPTZ,
    used_at TIMESTAMPTZ
);

CREATE INDEX password_recoveries_email_idx
    ON password_recoveries (email_hash, created_at DESC);
CREATE INDEX password_recoveries_ip_idx
    ON password_recoveries (request_ip, created_at DESC);
CREATE INDEX password_recoveries_user_idx
    ON password_recoveries (user_id, created_at DESC);
