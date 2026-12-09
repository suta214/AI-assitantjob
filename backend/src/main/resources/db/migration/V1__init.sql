-- JobAgent AI - schema initial (schema "app", distinct des tables n8n)

CREATE TABLE users (
    id                   UUID PRIMARY KEY,
    email                VARCHAR(320) NOT NULL UNIQUE,
    password_hash        VARCHAR(200) NOT NULL,
    full_name            VARCHAR(200),
    role                 VARCHAR(20)  NOT NULL,
    status               VARCHAR(20)  NOT NULL,
    onboarding_completed BOOLEAN      NOT NULL DEFAULT FALSE,
    failed_logins        INTEGER      NOT NULL DEFAULT 0,
    locked_until         TIMESTAMP WITH TIME ZONE,
    created_at           TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at           TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE password_reset_tokens (
    id         UUID PRIMARY KEY,
    user_id    UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    used_at    TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE consents (
    user_id         UUID PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    data_processing BOOLEAN NOT NULL DEFAULT FALSE,
    ai_processing   BOOLEAN NOT NULL DEFAULT FALSE,
    mailbox_reading BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE profiles (
    id         UUID PRIMARY KEY,
    user_id    UUID NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    data       TEXT NOT NULL,
    saved_once BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE preferences (
    id         UUID PRIMARY KEY,
    user_id    UUID NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    data       TEXT NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE documents (
    id          UUID PRIMARY KEY,
    user_id     UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type        VARCHAR(30)  NOT NULL,
    filename    VARCHAR(255) NOT NULL,
    mime_type   VARCHAR(120) NOT NULL,
    size_bytes  BIGINT       NOT NULL,
    version     INTEGER      NOT NULL,
    storage_key VARCHAR(200) NOT NULL UNIQUE,
    checksum    VARCHAR(64)  NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_documents_user ON documents (user_id, type);

CREATE TABLE sources (
    id         UUID PRIMARY KEY,
    name       VARCHAR(100) NOT NULL UNIQUE,
    type       VARCHAR(20)  NOT NULL,
    base_url   VARCHAR(500),
    enabled    BOOLEAN      NOT NULL DEFAULT TRUE,
    terms_note TEXT,
    last_sync  TIMESTAMP WITH TIME ZONE,
    last_error VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE job_offers (
    id                    UUID PRIMARY KEY,
    source_id             UUID NOT NULL REFERENCES sources (id),
    owner_user_id         UUID REFERENCES users (id) ON DELETE CASCADE,
    external_id           VARCHAR(300)  NOT NULL,
    canonical_url         VARCHAR(1000) NOT NULL,
    title                 VARCHAR(300)  NOT NULL,
    company               VARCHAR(300),
    location              VARCHAR(300),
    country               VARCHAR(2),
    remote_type           VARCHAR(20)   NOT NULL,
    contract_type         VARCHAR(20),
    description           TEXT          NOT NULL,
    recipient_email       VARCHAR(320),
    visa_status           VARCHAR(20)   NOT NULL,
    language_requirements TEXT,
    published_at          TIMESTAMP WITH TIME ZONE,
    expires_at            TIMESTAMP WITH TIME ZONE,
    expired               BOOLEAN       NOT NULL DEFAULT FALSE,
    collected_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_job_source_external UNIQUE (source_id, external_id)
);
CREATE INDEX idx_jobs_canonical ON job_offers (canonical_url);
CREATE INDEX idx_jobs_collected ON job_offers (collected_at);

CREATE TABLE matches (
    id            UUID PRIMARY KEY,
    user_id       UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    job_id        UUID NOT NULL REFERENCES job_offers (id) ON DELETE CASCADE,
    score         INTEGER     NOT NULL,
    decision      VARCHAR(20) NOT NULL,
    eligibility   VARCHAR(20) NOT NULL,
    explanation   TEXT        NOT NULL,
    model_version VARCHAR(60) NOT NULL,
    saved         BOOLEAN     NOT NULL DEFAULT FALSE,
    archived      BOOLEAN     NOT NULL DEFAULT FALSE,
    computed_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_match_user_job UNIQUE (user_id, job_id)
);
CREATE INDEX idx_matches_user_score ON matches (user_id, score);
CREATE INDEX idx_matches_user_created ON matches (user_id, created_at);

CREATE TABLE applications (
    id                     UUID PRIMARY KEY,
    user_id                UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    job_id                 UUID NOT NULL REFERENCES job_offers (id) ON DELETE CASCADE,
    status                 VARCHAR(30) NOT NULL,
    channel                VARCHAR(20) NOT NULL,
    recipient              VARCHAR(320),
    cover_letter           TEXT,
    email_subject          VARCHAR(300),
    email_body             TEXT,
    cv_variant             TEXT,
    answers                TEXT,
    warnings               TEXT,
    violations             TEXT,
    facts_used             TEXT,
    required_confirmations TEXT,
    confirmations          TEXT,
    content_version        INTEGER     NOT NULL DEFAULT 0,
    approved_version       INTEGER,
    approved_hash          VARCHAR(64),
    approved_at            TIMESTAMP WITH TIME ZONE,
    approved_by            VARCHAR(20),
    model_version          VARCHAR(80),
    notes                  TEXT,
    base_cv_id             UUID REFERENCES documents (id) ON DELETE SET NULL,
    idempotency_key        VARCHAR(100) UNIQUE,
    send_attempted_at      TIMESTAMP WITH TIME ZONE,
    sent_at                TIMESTAMP WITH TIME ZONE,
    external_id            VARCHAR(200),
    thread_id              VARCHAR(200),
    send_error             VARCHAR(500),
    follow_up_count        INTEGER     NOT NULL DEFAULT 0,
    last_follow_up_at      TIMESTAMP WITH TIME ZONE,
    last_message_at        TIMESTAMP WITH TIME ZONE,
    generation_error       VARCHAR(500),
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    row_version            BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uq_application_user_job UNIQUE (user_id, job_id)
);
CREATE INDEX idx_applications_user_status ON applications (user_id, status);
CREATE INDEX idx_applications_sent ON applications (sent_at);

CREATE TABLE application_documents (
    application_id UUID NOT NULL REFERENCES applications (id) ON DELETE CASCADE,
    document_id    UUID NOT NULL REFERENCES documents (id) ON DELETE CASCADE,
    PRIMARY KEY (application_id, document_id)
);

CREATE TABLE messages (
    id                       UUID PRIMARY KEY,
    application_id           UUID NOT NULL REFERENCES applications (id) ON DELETE CASCADE,
    user_id                  UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    external_id              VARCHAR(200),
    direction                VARCHAR(10) NOT NULL,
    kind                     VARCHAR(20) NOT NULL,
    subject                  VARCHAR(500),
    snippet                  TEXT,
    received_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    suggested_classification VARCHAR(30),
    classification           VARCHAR(30),
    confirmed                BOOLEAN NOT NULL DEFAULT FALSE,
    idempotency_key          VARCHAR(100) UNIQUE,
    created_at               TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_message_external UNIQUE (application_id, external_id)
);
CREATE INDEX idx_messages_user_created ON messages (user_id, direction, created_at);

CREATE TABLE agent_settings (
    user_id          UUID PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    status           VARCHAR(20) NOT NULL,
    mode             VARCHAR(20) NOT NULL,
    daily_send_quota INTEGER     NOT NULL,
    search_hour      INTEGER     NOT NULL,
    timezone         VARCHAR(60) NOT NULL,
    follow_up_days   INTEGER     NOT NULL,
    active_from      INTEGER     NOT NULL,
    active_to        INTEGER     NOT NULL,
    last_search_at   TIMESTAMP WITH TIME ZONE,
    last_error       VARCHAR(500),
    updated_at       TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE agent_runs (
    id          UUID PRIMARY KEY,
    user_id     UUID REFERENCES users (id) ON DELETE CASCADE,
    workflow    VARCHAR(30) NOT NULL,
    status      VARCHAR(20) NOT NULL,
    started_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    ended_at    TIMESTAMP WITH TIME ZONE,
    deadline_at TIMESTAMP WITH TIME ZONE NOT NULL,
    error_code  VARCHAR(80),
    summary     VARCHAR(1000)
);
CREATE INDEX idx_runs_user_started ON agent_runs (user_id, started_at);
CREATE INDEX idx_runs_status ON agent_runs (status);

CREATE TABLE audit_events (
    id          UUID PRIMARY KEY,
    user_id     UUID,
    action      VARCHAR(60) NOT NULL,
    entity_type VARCHAR(40),
    entity_id   UUID,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    metadata    TEXT
);
CREATE INDEX idx_audit_entity ON audit_events (entity_id, occurred_at);
CREATE INDEX idx_audit_user ON audit_events (user_id, occurred_at);

CREATE TABLE notifications (
    id         UUID PRIMARY KEY,
    user_id    UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type       VARCHAR(30)  NOT NULL,
    title      VARCHAR(200) NOT NULL,
    body       TEXT,
    link       VARCHAR(300),
    is_read    BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_notifications_user ON notifications (user_id, created_at);

CREATE TABLE gmail_connections (
    user_id            UUID PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    email              VARCHAR(320) NOT NULL,
    refresh_token_enc  TEXT NOT NULL,
    access_token_enc   TEXT,
    access_expires_at  TIMESTAMP WITH TIME ZONE,
    scopes             VARCHAR(500) NOT NULL,
    connected_at       TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE ai_usage (
    id            UUID PRIMARY KEY,
    user_id       UUID REFERENCES users (id) ON DELETE CASCADE,
    purpose       VARCHAR(40) NOT NULL,
    model         VARCHAR(80) NOT NULL,
    input_tokens  BIGINT NOT NULL DEFAULT 0,
    output_tokens BIGINT NOT NULL DEFAULT 0,
    success       BOOLEAN NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_ai_usage_user ON ai_usage (user_id, created_at);

-- Sources initiales. Les conditions d'utilisation doivent etre reverifiees avant tout usage commercial.
INSERT INTO sources (id, name, type, base_url, enabled, terms_note, created_at) VALUES
 ('00000000-0000-0000-0000-000000000001', 'Import manuel', 'MANUAL', NULL, TRUE,
  'Offres ajoutees manuellement par l''utilisatrice.', CURRENT_TIMESTAMP),
 ('00000000-0000-0000-0000-000000000002', 'Arbeitnow', 'API', 'https://www.arbeitnow.com/api/job-board-api', TRUE,
  'API publique gratuite (Allemagne/Europe, offres anglais et allemand). Citer la source et renvoyer vers l''offre originale.', CURRENT_TIMESTAMP),
 ('00000000-0000-0000-0000-000000000003', 'Remotive', 'API', 'https://remotive.com/api/remote-jobs', TRUE,
  'API publique d''offres en teletravail. Conditions : lien vers l''offre et mention de Remotive, interrogation limitee (quelques appels par jour).', CURRENT_TIMESTAMP);
