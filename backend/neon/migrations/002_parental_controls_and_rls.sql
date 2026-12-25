-- Blocked: Parental Controls & Row-Level Security (002)
-- Privacy principles:
--   1. Transparent enrollment with explicit mutual consent and revocation.
--   2. Strict data minimization: ONLY daily aggregated counts/seconds — never
--      message contents, browsing history, passwords, or keystrokes.
--   3. Normal SELF_CONTROL users are completely isolated from parental tables.

CREATE TABLE IF NOT EXISTS parental_links (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    parent_user_id      UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    child_user_id       UUID REFERENCES users(id) ON DELETE CASCADE,
    child_device_id     UUID NOT NULL REFERENCES devices(id) ON DELETE CASCADE,
    enrollment_code     TEXT UNIQUE NOT NULL,
    status              TEXT NOT NULL DEFAULT 'PENDING'
                        CHECK (status IN ('PENDING', 'ACTIVE', 'REVOKED')),
    consented_at        TIMESTAMPTZ,
    revoked_at          TIMESTAMPTZ,
    disclosure_version  TEXT NOT NULL DEFAULT '1.0',
    retention_days      INTEGER NOT NULL DEFAULT 30 CHECK (retention_days BETWEEN 7 AND 365),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_parental_links_parent ON parental_links(parent_user_id) WHERE status = 'ACTIVE';
CREATE INDEX IF NOT EXISTS idx_parental_links_child_device ON parental_links(child_device_id) WHERE status = 'ACTIVE';

CREATE TRIGGER trg_parental_links_updated_at
    BEFORE UPDATE ON parental_links
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE IF NOT EXISTS parental_exception_requests (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    link_id             UUID NOT NULL REFERENCES parental_links(id) ON DELETE CASCADE,
    rule_id             UUID NOT NULL REFERENCES blocking_rules(id) ON DELETE CASCADE,
    requested_minutes   INTEGER NOT NULL CHECK (requested_minutes BETWEEN 1 AND 120),
    reason              TEXT NOT NULL DEFAULT '',
    status              TEXT NOT NULL DEFAULT 'PENDING'
                        CHECK (status IN ('PENDING', 'APPROVED', 'DENIED', 'EXPIRED')),
    decided_by_user_id  UUID REFERENCES users(id) ON DELETE SET NULL,
    decided_at          TIMESTAMPTZ,
    expires_at          TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_parental_exceptions_pending
    ON parental_exception_requests(link_id, status) WHERE status = 'PENDING';

-- Strictly aggregated, data-minimized daily metrics (opt-in for parental mode only).
CREATE TABLE IF NOT EXISTS usage_aggregates_daily (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    link_id             UUID NOT NULL REFERENCES parental_links(id) ON DELETE CASCADE,
    date_key            DATE NOT NULL,
    target_package      TEXT NOT NULL,
    target_feature      TEXT NOT NULL,
    blocked_attempts    INTEGER NOT NULL DEFAULT 0 CHECK (blocked_attempts >= 0),
    measured_seconds    INTEGER NOT NULL DEFAULT 0 CHECK (measured_seconds >= 0),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (link_id, date_key, target_package, target_feature)
);

CREATE INDEX IF NOT EXISTS idx_usage_aggregates_link_date
    ON usage_aggregates_daily(link_id, date_key DESC);

-- Enable Row-Level Security (API sets app.current_user_id per transaction).
ALTER TABLE blocking_rules ENABLE ROW LEVEL SECURITY;
ALTER TABLE rule_schedules ENABLE ROW LEVEL SECURITY;
ALTER TABLE rule_exceptions ENABLE ROW LEVEL SECURITY;
ALTER TABLE config_backups ENABLE ROW LEVEL SECURITY;
ALTER TABLE devices ENABLE ROW LEVEL SECURITY;
ALTER TABLE parental_links ENABLE ROW LEVEL SECURITY;
ALTER TABLE parental_exception_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE usage_aggregates_daily ENABLE ROW LEVEL SECURITY;

CREATE POLICY rls_devices_owner ON devices
    USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::UUID);

CREATE POLICY rls_rules_owner ON blocking_rules
    USING (
        user_id = NULLIF(current_setting('app.current_user_id', true), '')::UUID
        OR (
            is_parent_managed = TRUE
            AND owner_device_id IN (
                SELECT child_device_id FROM parental_links
                WHERE status = 'ACTIVE'
                  AND parent_user_id = NULLIF(current_setting('app.current_user_id', true), '')::UUID
            )
        )
    );

CREATE POLICY rls_schedules_via_rule ON rule_schedules
    USING (rule_id IN (SELECT id FROM blocking_rules));

CREATE POLICY rls_exceptions_via_rule ON rule_exceptions
    USING (rule_id IN (SELECT id FROM blocking_rules));

CREATE POLICY rls_backups_owner ON config_backups
    USING (user_id = NULLIF(current_setting('app.current_user_id', true), '')::UUID);

CREATE POLICY rls_parental_links_party ON parental_links
    USING (
        parent_user_id = NULLIF(current_setting('app.current_user_id', true), '')::UUID
        OR child_user_id = NULLIF(current_setting('app.current_user_id', true), '')::UUID
    );

CREATE POLICY rls_parental_exceptions_party ON parental_exception_requests
    USING (link_id IN (SELECT id FROM parental_links));

CREATE POLICY rls_usage_aggregates_party ON usage_aggregates_daily
    USING (link_id IN (SELECT id FROM parental_links));
