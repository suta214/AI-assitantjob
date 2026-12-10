-- OpportunityAI, etape S1 : opportunites unifiees (emploi / academique / bourse / formation),
-- campagnes de recherche, executions. Migration additive : aucune donnee existante n'est supprimee,
-- les noms de tables existants sont conserves (job_offers porte desormais toutes les familles).

-- 1. Opportunites unifiees ------------------------------------------------------------
ALTER TABLE job_offers ADD COLUMN family VARCHAR(20) NOT NULL DEFAULT 'JOB';
ALTER TABLE job_offers ADD COLUMN category VARCHAR(40);
ALTER TABLE job_offers ADD COLUMN availability VARCHAR(20) NOT NULL DEFAULT 'TO_VERIFY';
ALTER TABLE job_offers ADD COLUMN deadline_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE job_offers ADD COLUMN last_verified_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE job_offers ADD COLUMN details TEXT;

-- Offres deja collectees : leur categorie est leur type de contrat ; elles etaient en ligne
-- au moment de la collecte (date de verification = date de collecte), sauf celles expirees.
UPDATE job_offers SET category = contract_type WHERE category IS NULL;
UPDATE job_offers SET availability = CASE WHEN expired THEN 'CLOSED' ELSE 'OPEN' END,
                      last_verified_at = collected_at;

ALTER TABLE job_offers ADD CONSTRAINT ck_offer_family
    CHECK (family IN ('JOB', 'ACADEMIC', 'SCHOLARSHIP', 'TRAINING'));
ALTER TABLE job_offers ADD CONSTRAINT ck_offer_availability
    CHECK (availability IN ('OPEN', 'CLOSED', 'TO_VERIFY'));
CREATE INDEX idx_jobs_family ON job_offers (family, availability);
CREATE INDEX idx_jobs_deadline ON job_offers (deadline_at);

-- 2. Sources typees par famille ------------------------------------------------------
ALTER TABLE sources ADD COLUMN family VARCHAR(20) NOT NULL DEFAULT 'JOB';
ALTER TABLE sources ADD COLUMN official BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE sources ADD CONSTRAINT ck_source_family
    CHECK (family IN ('JOB', 'ACADEMIC', 'SCHOLARSHIP', 'TRAINING'));

-- 3. Campagnes -----------------------------------------------------------------------
CREATE TABLE campaigns (
    id               UUID PRIMARY KEY,
    user_id          UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name             VARCHAR(120) NOT NULL,
    family           VARCHAR(20)  NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    mode             VARCHAR(20)  NOT NULL,
    criteria         TEXT         NOT NULL,
    criteria_version INTEGER      NOT NULL DEFAULT 1,
    schedule         TEXT         NOT NULL,
    min_score        INTEGER      NOT NULL,
    daily_quota      INTEGER      NOT NULL,
    weekly_quota     INTEGER      NOT NULL,
    document_ids     TEXT         NOT NULL,
    starts_on        DATE,
    ends_on          DATE,
    next_run_at      TIMESTAMP WITH TIME ZONE,
    last_run_at      TIMESTAMP WITH TIME ZONE,
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    version          BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT ck_campaign_family CHECK (family IN ('JOB', 'ACADEMIC', 'SCHOLARSHIP', 'TRAINING')),
    CONSTRAINT ck_campaign_status CHECK (status IN ('DRAFT', 'ACTIVE', 'PAUSED', 'ENDED', 'ARCHIVED')),
    CONSTRAINT ck_campaign_mode CHECK (mode IN ('SEARCH_ONLY', 'ASSISTED', 'AUTOMATIC')),
    CONSTRAINT ck_campaign_score CHECK (min_score BETWEEN 0 AND 100),
    CONSTRAINT ck_campaign_quotas CHECK (daily_quota >= 0 AND weekly_quota >= daily_quota),
    CONSTRAINT ck_campaign_dates CHECK (ends_on IS NULL OR starts_on IS NULL OR ends_on >= starts_on)
);
CREATE INDEX idx_campaigns_user ON campaigns (user_id, status);
CREATE INDEX idx_campaigns_due ON campaigns (status, next_run_at);

-- 4. Executions de campagne (historique) ---------------------------------------------
CREATE TABLE campaign_executions (
    id               UUID PRIMARY KEY,
    campaign_id      UUID        NOT NULL REFERENCES campaigns (id) ON DELETE CASCADE,
    user_id          UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    trigger_type     VARCHAR(20) NOT NULL,
    status           VARCHAR(20) NOT NULL,
    criteria_version INTEGER     NOT NULL,
    started_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    ended_at         TIMESTAMP WITH TIME ZONE,
    found_count      INTEGER     NOT NULL DEFAULT 0,
    new_count        INTEGER     NOT NULL DEFAULT 0,
    error_code       VARCHAR(80),
    summary          VARCHAR(1000),
    CONSTRAINT ck_exec_trigger CHECK (trigger_type IN ('MANUAL', 'SCHEDULED')),
    CONSTRAINT ck_exec_status CHECK (status IN ('PENDING', 'RUNNING', 'SUCCEEDED', 'FAILED', 'CANCELLED'))
);
CREATE INDEX idx_exec_campaign ON campaign_executions (campaign_id, started_at);
CREATE INDEX idx_exec_user ON campaign_executions (user_id, started_at);

-- 5. Lien campagne -> opportunites trouvees (une opportunite peut servir plusieurs campagnes)
CREATE TABLE campaign_opportunities (
    campaign_id   UUID NOT NULL REFERENCES campaigns (id) ON DELETE CASCADE,
    job_id        UUID NOT NULL REFERENCES job_offers (id) ON DELETE CASCADE,
    first_seen_at TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (campaign_id, job_id)
);
CREATE INDEX idx_campopp_job ON campaign_opportunities (job_id);
