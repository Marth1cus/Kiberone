CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255),
    phone VARCHAR(32),
    password_hash TEXT NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('PARENT', 'TEACHER', 'MANAGER')),
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'BLOCKED')),
    bio TEXT NOT NULL DEFAULT '',
    experience VARCHAR(255) NOT NULL DEFAULT '',
    wishes TEXT NOT NULL DEFAULT '',
    device_token TEXT,
    device_token_updated_at TIMESTAMPTZ,
    must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ,
    CHECK (email IS NOT NULL OR phone IS NOT NULL)
);

CREATE UNIQUE INDEX users_email_unique ON users (lower(email))
    WHERE email IS NOT NULL AND deleted_at IS NULL;
CREATE UNIQUE INDEX users_phone_unique ON users (phone)
    WHERE phone IS NOT NULL AND deleted_at IS NULL;
CREATE UNIQUE INDEX users_device_token_unique ON users (device_token)
    WHERE device_token IS NOT NULL AND deleted_at IS NULL;
CREATE INDEX users_role_status_idx ON users (role, status) WHERE deleted_at IS NULL;

CREATE TABLE auth_sessions (
    id UUID PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    refresh_token_hash TEXT NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_used_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX auth_sessions_user_idx ON auth_sessions (user_id);

CREATE TABLE groups (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    age_category VARCHAR(20) NOT NULL CHECK (age_category IN ('JUNIOR', 'MIDDLE', 'SENIOR')),
    teacher_id BIGINT NOT NULL REFERENCES users(id),
    room VARCHAR(50) NOT NULL DEFAULT '1',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ
);
CREATE UNIQUE INDEX groups_name_unique ON groups (lower(name)) WHERE deleted_at IS NULL;
CREATE INDEX groups_teacher_idx ON groups (teacher_id);

CREATE TABLE children (
    id BIGSERIAL PRIMARY KEY,
    parent_id BIGINT NOT NULL REFERENCES users(id),
    full_name VARCHAR(150) NOT NULL,
    birth_date DATE NOT NULL,
    group_id BIGINT REFERENCES groups(id),
    notes TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ
);
CREATE INDEX children_parent_idx ON children (parent_id) WHERE deleted_at IS NULL;
CREATE INDEX children_group_idx ON children (group_id) WHERE deleted_at IS NULL;

CREATE TABLE topics (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    module VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ
);
CREATE INDEX topics_module_idx ON topics (module) WHERE deleted_at IS NULL;

CREATE TABLE lessons (
    id BIGSERIAL PRIMARY KEY,
    group_id BIGINT NOT NULL REFERENCES groups(id),
    teacher_id BIGINT NOT NULL REFERENCES users(id),
    topic_id BIGINT NOT NULL REFERENCES topics(id),
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL,
    room VARCHAR(50) NOT NULL DEFAULT '1',
    capacity INTEGER NOT NULL CHECK (capacity > 0),
    status VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED' CHECK (status IN ('SCHEDULED', 'CANCELLED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ,
    CHECK (ends_at > starts_at)
);
CREATE INDEX lessons_start_idx ON lessons (starts_at) WHERE deleted_at IS NULL;
CREATE INDEX lessons_teacher_idx ON lessons (teacher_id, starts_at) WHERE deleted_at IS NULL;
CREATE INDEX lessons_group_idx ON lessons (group_id, starts_at) WHERE deleted_at IS NULL;

CREATE TABLE bookings (
    id BIGSERIAL PRIMARY KEY,
    lesson_id BIGINT NOT NULL REFERENCES lessons(id),
    child_id BIGINT NOT NULL REFERENCES children(id),
    status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE', 'WAITING', 'CANCELLED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    cancelled_at TIMESTAMPTZ
);
CREATE UNIQUE INDEX bookings_active_unique ON bookings (lesson_id, child_id)
    WHERE status IN ('ACTIVE', 'WAITING');
CREATE INDEX bookings_lesson_status_idx ON bookings (lesson_id, status, created_at, id);
CREATE INDEX bookings_child_idx ON bookings (child_id, created_at DESC);

CREATE TABLE grades (
    id BIGSERIAL PRIMARY KEY,
    lesson_id BIGINT NOT NULL REFERENCES lessons(id),
    child_id BIGINT NOT NULL REFERENCES children(id),
    attended BOOLEAN NOT NULL,
    score SMALLINT CHECK (score IS NULL OR score BETWEEN 1 AND 5),
    comment TEXT NOT NULL DEFAULT '',
    created_by BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (lesson_id, child_id),
    CHECK ((attended AND score IS NOT NULL) OR (NOT attended AND score IS NULL))
);

CREATE TABLE cyberon_transactions (
    id BIGSERIAL PRIMARY KEY,
    child_id BIGINT NOT NULL REFERENCES children(id),
    amount INTEGER NOT NULL CHECK (amount <> 0),
    reason VARCHAR(300) NOT NULL,
    created_by BIGINT NOT NULL REFERENCES users(id),
    idempotency_key VARCHAR(100) NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX cyberon_transactions_child_idx ON cyberon_transactions (child_id, created_at DESC);

CREATE TABLE reviews (
    id BIGSERIAL PRIMARY KEY,
    teacher_id BIGINT NOT NULL REFERENCES users(id),
    parent_id BIGINT NOT NULL REFERENCES users(id),
    rating SMALLINT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    text VARCHAR(500) NOT NULL,
    reply_text VARCHAR(500),
    replied_by BIGINT REFERENCES users(id),
    replied_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ
);
CREATE INDEX reviews_teacher_idx ON reviews (teacher_id, created_at DESC) WHERE deleted_at IS NULL;
CREATE INDEX reviews_parent_idx ON reviews (parent_id, created_at DESC) WHERE deleted_at IS NULL;

CREATE TABLE materials (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    pdf_url TEXT NOT NULL,
    created_by BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ
);

CREATE TABLE notification_settings (
    user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    lessons_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    cyberons_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    reviews_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE notification_jobs (
    id BIGSERIAL PRIMARY KEY,
    type VARCHAR(60) NOT NULL,
    user_id BIGINT NOT NULL REFERENCES users(id),
    channel VARCHAR(20) NOT NULL CHECK (channel IN ('LESSONS', 'CYBERONS', 'REVIEWS')),
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    send_at TIMESTAMPTZ NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'SENDING', 'SENT', 'FAILED')),
    dedupe_key VARCHAR(255) NOT NULL UNIQUE,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    sent_at TIMESTAMPTZ
);
CREATE INDEX notification_jobs_due_idx ON notification_jobs (status, send_at);
