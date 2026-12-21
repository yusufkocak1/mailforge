CREATE TABLE tenant (
    id                  BIGSERIAL PRIMARY KEY,
    name                VARCHAR(200) NOT NULL,
    slug                VARCHAR(64)  NOT NULL UNIQUE,
    status              VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    plan_code           VARCHAR(32)  NOT NULL DEFAULT 'STANDARD',
    smtp_enabled        BOOLEAN      NOT NULL DEFAULT FALSE,
    inbox_enabled       BOOLEAN      NOT NULL DEFAULT FALSE,
    daily_send_limit    INTEGER      NOT NULL DEFAULT 0,
    storage_quota_mb    INTEGER      NOT NULL DEFAULT 0,
    max_domains         INTEGER      NOT NULL DEFAULT 0,
    max_mailboxes       INTEGER      NOT NULL DEFAULT 0,
    owner_email         VARCHAR(254),
    external_source     VARCHAR(32),
    external_org_id     VARCHAR(64),
    webhook_url         VARCHAR(500),
    webhook_secret_enc  TEXT,
    suspended_reason    VARCHAR(500),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT tenant_status_chk CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    CONSTRAINT tenant_external_uq UNIQUE (external_source, external_org_id)
);

CREATE TABLE app_user (
    id               BIGSERIAL PRIMARY KEY,
    tenant_id        BIGINT REFERENCES tenant (id) ON DELETE CASCADE,
    email            VARCHAR(254) NOT NULL UNIQUE,
    password_hash    VARCHAR(100) NOT NULL,
    full_name        VARCHAR(200) NOT NULL,
    role             VARCHAR(24)  NOT NULL,
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    totp_secret_enc  TEXT,
    totp_enabled     BOOLEAN      NOT NULL DEFAULT FALSE,
    last_login_at    TIMESTAMPTZ,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT app_user_role_chk CHECK (role IN ('SUPER_ADMIN', 'TENANT_ADMIN', 'TENANT_USER')),
    CONSTRAINT app_user_tenant_chk CHECK ((role = 'SUPER_ADMIN') = (tenant_id IS NULL))
);

CREATE TABLE domain (
    id                  BIGSERIAL PRIMARY KEY,
    tenant_id           BIGINT       NOT NULL REFERENCES tenant (id) ON DELETE CASCADE,
    name                VARCHAR(253) NOT NULL UNIQUE,
    verification_token  VARCHAR(64)  NOT NULL,
    verified            BOOLEAN      NOT NULL DEFAULT FALSE,
    verified_at         TIMESTAMPTZ,
    active              BOOLEAN      NOT NULL DEFAULT TRUE,
    mx_ok               BOOLEAN      NOT NULL DEFAULT FALSE,
    spf_ok              BOOLEAN      NOT NULL DEFAULT FALSE,
    dkim_ok             BOOLEAN      NOT NULL DEFAULT FALSE,
    dmarc_ok            BOOLEAN      NOT NULL DEFAULT FALSE,
    last_checked_at     TIMESTAMPTZ,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX domain_tenant_idx ON domain (tenant_id);

CREATE TABLE dkim_key (
    id               BIGSERIAL PRIMARY KEY,
    domain_id        BIGINT      NOT NULL REFERENCES domain (id) ON DELETE CASCADE,
    selector         VARCHAR(63) NOT NULL,
    public_key       TEXT        NOT NULL,
    private_key_enc  TEXT        NOT NULL,
    active           BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    retired_at       TIMESTAMPTZ,
    CONSTRAINT dkim_key_selector_uq UNIQUE (domain_id, selector)
);
CREATE UNIQUE INDEX dkim_key_active_uq ON dkim_key (domain_id) WHERE active;

CREATE TABLE mailbox (
    id             BIGSERIAL PRIMARY KEY,
    tenant_id      BIGINT       NOT NULL REFERENCES tenant (id) ON DELETE CASCADE,
    domain_id      BIGINT       NOT NULL REFERENCES domain (id) ON DELETE CASCADE,
    local_part     VARCHAR(64)  NOT NULL,
    address        VARCHAR(320) NOT NULL UNIQUE,
    password_hash  VARCHAR(100) NOT NULL,
    display_name   VARCHAR(200),
    quota_mb       INTEGER      NOT NULL DEFAULT 1024,
    active         BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX mailbox_tenant_idx ON mailbox (tenant_id);

CREATE TABLE mail_alias (
    id            BIGSERIAL PRIMARY KEY,
    tenant_id     BIGINT       NOT NULL REFERENCES tenant (id) ON DELETE CASCADE,
    domain_id     BIGINT       NOT NULL REFERENCES domain (id) ON DELETE CASCADE,
    source        VARCHAR(320) NOT NULL UNIQUE,
    destinations  TEXT         NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX mail_alias_tenant_idx ON mail_alias (tenant_id);

CREATE TABLE smtp_credential (
    id                BIGSERIAL PRIMARY KEY,
    tenant_id         BIGINT       NOT NULL REFERENCES tenant (id) ON DELETE CASCADE,
    name              VARCHAR(120) NOT NULL,
    username          VARCHAR(64)  NOT NULL UNIQUE,
    password_hash     VARCHAR(100) NOT NULL,
    per_minute_limit  INTEGER      NOT NULL DEFAULT 0,
    per_hour_limit    INTEGER      NOT NULL DEFAULT 0,
    per_day_limit     INTEGER      NOT NULL DEFAULT 0,
    allowed_ips       TEXT,
    status            VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
    suspended_reason  VARCHAR(500),
    last_used_at      TIMESTAMPTZ,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT smtp_credential_status_chk CHECK (status IN ('ACTIVE', 'SUSPENDED', 'REVOKED'))
);
CREATE INDEX smtp_credential_tenant_idx ON smtp_credential (tenant_id);

CREATE TABLE smtp_credential_domain (
    credential_id  BIGINT NOT NULL REFERENCES smtp_credential (id) ON DELETE CASCADE,
    domain_id      BIGINT NOT NULL REFERENCES domain (id) ON DELETE CASCADE,
    PRIMARY KEY (credential_id, domain_id)
);

CREATE TABLE send_counter (
    subject_type  VARCHAR(16) NOT NULL,
    subject_id    BIGINT      NOT NULL,
    window_type   VARCHAR(8)  NOT NULL,
    window_start  TIMESTAMPTZ NOT NULL,
    count         INTEGER     NOT NULL DEFAULT 0,
    PRIMARY KEY (subject_type, subject_id, window_type, window_start)
);

CREATE TABLE outbound_message (
    id               BIGSERIAL PRIMARY KEY,
    queue_id         VARCHAR(32)  NOT NULL,
    tenant_id        BIGINT       NOT NULL REFERENCES tenant (id) ON DELETE CASCADE,
    credential_id    BIGINT REFERENCES smtp_credential (id) ON DELETE SET NULL,
    mailbox_id       BIGINT REFERENCES mailbox (id) ON DELETE SET NULL,
    login            VARCHAR(320) NOT NULL,
    sender           VARCHAR(320),
    message_id       VARCHAR(500),
    recipient_count  INTEGER      NOT NULL DEFAULT 0,
    size_bytes       BIGINT       NOT NULL DEFAULT 0,
    client_address   VARCHAR(64),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX outbound_message_queue_idx ON outbound_message (queue_id, created_at DESC);
CREATE INDEX outbound_message_tenant_idx ON outbound_message (tenant_id, created_at DESC);

CREATE TABLE delivery_event (
    id                BIGSERIAL PRIMARY KEY,
    message_id        BIGINT       NOT NULL REFERENCES outbound_message (id) ON DELETE CASCADE,
    tenant_id         BIGINT       NOT NULL REFERENCES tenant (id) ON DELETE CASCADE,
    recipient         VARCHAR(320) NOT NULL,
    status            VARCHAR(16)  NOT NULL,
    dsn               VARCHAR(16),
    detail            TEXT,
    relay             VARCHAR(255),
    occurred_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    webhook_state     VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
    webhook_attempts  INTEGER      NOT NULL DEFAULT 0,
    webhook_next_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT delivery_event_status_chk CHECK (status IN ('SENT', 'DEFERRED', 'BOUNCED', 'EXPIRED')),
    CONSTRAINT delivery_event_webhook_chk CHECK (webhook_state IN ('PENDING', 'DELIVERED', 'FAILED', 'SKIPPED'))
);
CREATE INDEX delivery_event_tenant_idx ON delivery_event (tenant_id, occurred_at DESC);
CREATE INDEX delivery_event_message_idx ON delivery_event (message_id);
CREATE INDEX delivery_event_webhook_idx ON delivery_event (webhook_next_at) WHERE webhook_state = 'PENDING';

CREATE TABLE maillog_cursor (
    id          INTEGER PRIMARY KEY,
    file_key    VARCHAR(128) NOT NULL,
    position    BIGINT       NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT maillog_cursor_single_row CHECK (id = 1)
);

CREATE TABLE audit_log (
    id           BIGSERIAL PRIMARY KEY,
    tenant_id    BIGINT REFERENCES tenant (id) ON DELETE SET NULL,
    actor_id     BIGINT,
    actor_label  VARCHAR(254) NOT NULL,
    action       VARCHAR(64)  NOT NULL,
    target_type  VARCHAR(32),
    target_id    VARCHAR(64),
    detail       TEXT,
    ip_address   VARCHAR(64),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX audit_log_tenant_idx ON audit_log (tenant_id, created_at DESC);

-- Read-only surface for Postfix and Dovecot (role mail_reader). Keep these
-- column names stable: engine configs depend on them, not on the tables.
CREATE VIEW mail_inbox_domain AS
SELECT d.name
FROM domain d
JOIN tenant t ON t.id = d.tenant_id
WHERE d.active AND d.verified AND t.inbox_enabled AND t.status = 'ACTIVE';

CREATE VIEW mail_mailbox AS
SELECT m.address,
       m.local_part,
       d.name AS domain,
       m.password_hash,
       m.quota_mb::BIGINT * 1024 * 1024 AS quota_bytes
FROM mailbox m
JOIN domain d ON d.id = m.domain_id
JOIN tenant t ON t.id = m.tenant_id
WHERE m.active AND d.active AND d.verified AND t.inbox_enabled AND t.status = 'ACTIVE';

CREATE VIEW mail_alias_map AS
SELECT a.source,
       a.destinations AS destination
FROM mail_alias a
JOIN domain d ON d.id = a.domain_id
JOIN tenant t ON t.id = a.tenant_id
WHERE a.active AND d.active AND d.verified AND t.inbox_enabled AND t.status = 'ACTIVE';

CREATE VIEW mail_sender_login AS
SELECT '@' || d.name AS pattern, c.username AS login
FROM smtp_credential c
JOIN tenant t ON t.id = c.tenant_id
JOIN domain d ON d.tenant_id = c.tenant_id
WHERE c.status = 'ACTIVE' AND t.status = 'ACTIVE' AND t.smtp_enabled
  AND d.active AND d.verified
  AND (NOT EXISTS (SELECT 1 FROM smtp_credential_domain cd WHERE cd.credential_id = c.id)
       OR EXISTS (SELECT 1 FROM smtp_credential_domain cd WHERE cd.credential_id = c.id AND cd.domain_id = d.id))
UNION ALL
SELECT mm.address AS pattern, mm.address AS login
FROM mail_mailbox mm
UNION ALL
SELECT am.source AS pattern, mm.address AS login
FROM mail_alias_map am
JOIN mail_mailbox mm ON mm.address = ANY (string_to_array(replace(am.destination, ' ', ''), ','));

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'mail_reader') THEN
        CREATE ROLE mail_reader;
    END IF;
END
$$;

GRANT USAGE ON SCHEMA ${flyway:defaultSchema} TO mail_reader;
GRANT SELECT ON mail_inbox_domain, mail_mailbox, mail_alias_map, mail_sender_login TO mail_reader;
