CREATE TABLE terms_acceptances (
    user_id BIGINT NOT NULL REFERENCES users(id),
    version VARCHAR(32) NOT NULL,
    accepted_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, version)
);
