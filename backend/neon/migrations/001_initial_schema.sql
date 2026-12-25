-- Blocked: Neon PostgreSQL Initial Schema (001)
-- Local-first architecture: cloud sync is strictly optional.
-- The Android client NEVER connects to PostgreSQL directly; it communicates
-- exclusively over HTTPS with the Sync API which holds server-side credentials.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE OR REPLACE FUNCTION set_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TABLE IF NOT EXISTS users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email           TEXT UNIQUE NOT NULL,
    password_hash   TEXT NOT NULL,
    display_name    TEXT,
    locale          TEXT NOT NULL DEFAULT 'en',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at      TIMESTAMPTZ
);

CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE IF NOT EXISTS devices (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    device_code     TEXT UNIQUE NOT NULL,
    device_label    TEXT NOT NULL,
    platform        TEXT NOT NULL DEFAULT 'android',
    os_version      TEXT,
    app_version     TEXT,
    role            TEXT NOT NULL DEFAULT 'SELF_CONTROL'
                    CHECK (role IN ('SELF_CONTROL', 'PARENT', 'CHILD')),
    last_seen_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    revoked_at      TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_devices_user_id ON devices(user_id) WHERE revoked_at IS NULL;

CREATE TRIGGER trg_devices_updated_at
    BEFORE UPDATE ON devices
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE IF NOT EXISTS blocking_rules (
    id                          UUID PRIMARY KEY,
    user_id                     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    owner_device_id             UUID REFERENCES devices(id) ON DELETE SET NULL,
    name                        TEXT NOT NULL,
    target_package              TEXT,
    target_feature              TEXT NOT NULL CHECK (target_feature IN (
                                    'YOUTUBE_SHORTS',
                                    'INSTAGRAM_REELS',
                                    'TIKTOK_FOR_YOU',
                                    'REDDIT_FEEDS',
                                    'BROWSER_URL_PATTERN',
                                    'NETWORK_DOMAIN',
                                    'WHOLE_APP'
                                )),
    blocking_method             TEXT NOT NULL CHECK (blocking_method IN (
                                    'ACCESSIBILITY_FEATURE',
                                    'ACCESSIBILITY_APP',
                                    'VPN_LOCAL_DNS',
                                    'USAGE_LIMIT'
                                )),
    enforcement_behaviour       TEXT NOT NULL CHECK (enforcement_behaviour IN (
                                    'NAVIGATE_BACK_WITH_BANNER',
                                    'REDIRECT_SAFE_TAB_WITH_BANNER',
                                    'BLOCK_OVERLAY',
                                    'VPN_NXDOMAIN'
                                )),
    is_enabled                  BOOLEAN NOT NULL DEFAULT TRUE,
    priority                    INTEGER NOT NULL DEFAULT 100 CHECK (priority BETWEEN 0 AND 1000),
    daily_allowance_seconds     INTEGER CHECK (daily_allowance_seconds IS NULL OR daily_allowance_seconds >= 0),
    custom_message              TEXT NOT NULL DEFAULT '',
    domain_patterns             TEXT[] NOT NULL DEFAULT '{}',
    url_patterns                TEXT[] NOT NULL DEFAULT '{}',
    subreddit_patterns          TEXT[] NOT NULL DEFAULT '{}',
    allow_temporary_override    BOOLEAN NOT NULL DEFAULT TRUE,
    override_duration_minutes   INTEGER NOT NULL DEFAULT 5 CHECK (override_duration_minutes BETWEEN 1 AND 120),
    max_overrides_per_day       INTEGER NOT NULL DEFAULT 2 CHECK (max_overrides_per_day BETWEEN 0 AND 20),
    is_parent_managed           BOOLEAN NOT NULL DEFAULT FALSE,
    version                     BIGINT NOT NULL DEFAULT 1,
    created_at                  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at                  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at                  TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_blocking_rules_user_updated
    ON blocking_rules(user_id, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_blocking_rules_active
    ON blocking_rules(user_id, target_package)
    WHERE deleted_at IS NULL AND is_enabled = TRUE;

CREATE TRIGGER trg_blocking_rules_updated_at
    BEFORE UPDATE ON blocking_rules
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE IF NOT EXISTS rule_schedules (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    rule_id         UUID NOT NULL REFERENCES blocking_rules(id) ON DELETE CASCADE,
    always_active   BOOLEAN NOT NULL DEFAULT TRUE,
    days_of_week    SMALLINT[] NOT NULL DEFAULT '{1,2,3,4,5,6,7}',
    start_minute    SMALLINT NOT NULL DEFAULT 0 CHECK (start_minute BETWEEN 0 AND 1439),
    end_minute      SMALLINT NOT NULL DEFAULT 1439 CHECK (end_minute BETWEEN 0 AND 1439),
    timezone_id     TEXT NOT NULL DEFAULT 'UTC',
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_rule_schedules_rule_id ON rule_schedules(rule_id);

CREATE TABLE IF NOT EXISTS rule_exceptions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    rule_id         UUID NOT NULL REFERENCES blocking_rules(id) ON DELETE CASCADE,
    exception_type  TEXT NOT NULL CHECK (exception_type IN (
                        'WHITELIST_DOMAIN',
                        'WHITELIST_URL_PATTERN',
                        'WHITELIST_CHANNEL',
                        'WHITELIST_KEYWORD',
                        'WHITELIST_PACKAGE'
                    )),
    pattern         TEXT NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (rule_id, exception_type, pattern)
);

CREATE INDEX IF NOT EXISTS idx_rule_exceptions_rule_id ON rule_exceptions(rule_id);

CREATE TABLE IF NOT EXISTS config_backups (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    schema_version  INTEGER NOT NULL DEFAULT 1,
    label           TEXT NOT NULL,
    payload_json    JSONB NOT NULL,
    checksum_sha256 TEXT NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_config_backups_user_created
    ON config_backups(user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS sync_cursors (
    device_id       UUID PRIMARY KEY REFERENCES devices(id) ON DELETE CASCADE,
    last_pulled_at  TIMESTAMPTZ NOT NULL DEFAULT to_timestamp(0),
    last_pushed_at  TIMESTAMPTZ NOT NULL DEFAULT to_timestamp(0),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
