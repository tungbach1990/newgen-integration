-- Integration service schema (greenfield)
CREATE SCHEMA IF NOT EXISTS newgen_integration;
SET search_path TO newgen_integration;

CREATE TABLE IF NOT EXISTS provider_identities (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(100) NOT NULL,
    provider VARCHAR(50) NOT NULL,
    provider_subject VARCHAR(150) NOT NULL,
    phone_snapshot VARCHAR(100),
    internal_user_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE', 'DISABLED')),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_provider_identities_tenant_provider_subject UNIQUE (tenant_id, provider, provider_subject)
);

CREATE TABLE IF NOT EXISTS vendor_registrations (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(100) NOT NULL,
    vendor VARCHAR(50) NOT NULL,
    internal_user_id UUID NOT NULL,
    provider_identity_id BIGINT NOT NULL,
    vendor_account_ref VARCHAR(150),
    status VARCHAR(30) NOT NULL CHECK (status IN ('ACTIVE', 'PENDING_MANUAL', 'FAILED')),
    last_error_code VARCHAR(120),
    last_error_message TEXT,
    retry_count INTEGER NOT NULL DEFAULT 0,
    next_retry_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_vendor_registrations_tenant_vendor_user UNIQUE (tenant_id, vendor, internal_user_id),
    CONSTRAINT fk_vendor_registrations_provider_identity
        FOREIGN KEY (provider_identity_id) REFERENCES provider_identities (id)
);

CREATE TABLE IF NOT EXISTS integration_connections (
    id BIGSERIAL PRIMARY KEY,
    partner_type VARCHAR(20) NOT NULL CHECK (partner_type IN ('PROVIDER', 'VENDOR')),
    partner_key VARCHAR(50) NOT NULL,
    operation_key VARCHAR(50) NOT NULL,
    base_url VARCHAR(500) NOT NULL,
    endpoint_path VARCHAR(500) NOT NULL,
    http_method VARCHAR(10) NOT NULL CHECK (http_method IN ('GET', 'POST', 'PUT', 'PATCH', 'DELETE')),
    auth_type VARCHAR(20) NOT NULL CHECK (auth_type IN ('NONE', 'API_KEY', 'BEARER', 'BASIC', 'HEADER')),
    auth_config_json TEXT,
    headers_json TEXT,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    timeout_ms INTEGER,
    retry_max INTEGER,
    tls_insecure BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_integration_connections_partner_operation
        UNIQUE (partner_type, partner_key, operation_key)
);

CREATE TABLE IF NOT EXISTS integration_jobs (
    id BIGSERIAL PRIMARY KEY,
    job_id VARCHAR(120) NOT NULL,
    job_type VARCHAR(50) NOT NULL CHECK (job_type IN ('VENDOR_RETRY', 'OPS_MANUAL_RETRY')),
    status VARCHAR(20) NOT NULL CHECK (status IN ('RUNNING', 'SUCCESS', 'FAILED')),
    summary_json TEXT,
    started_at TIMESTAMP,
    ended_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_integration_jobs_job_id UNIQUE (job_id)
);

CREATE TABLE IF NOT EXISTS integration_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    tenant_id VARCHAR(100),
    actor_type VARCHAR(20) NOT NULL CHECK (actor_type IN ('system', 'ops', 'user')),
    actor_ref VARCHAR(120),
    action VARCHAR(50) NOT NULL CHECK (action IN ('provider_exchange', 'vendor_register', 'vendor_retry')),
    target_ref VARCHAR(150),
    request_id VARCHAR(120),
    trace_id VARCHAR(120),
    before_json TEXT,
    after_json TEXT,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_provider_identities_internal_user
    ON provider_identities (internal_user_id);
CREATE INDEX IF NOT EXISTS idx_provider_identities_phone_snapshot
    ON provider_identities (phone_snapshot);
CREATE INDEX IF NOT EXISTS idx_vendor_registrations_vendor_status_next_retry
    ON vendor_registrations (vendor, status, next_retry_at);
CREATE INDEX IF NOT EXISTS idx_vendor_registrations_provider_identity
    ON vendor_registrations (provider_identity_id);
CREATE INDEX IF NOT EXISTS idx_integration_connections_lookup
    ON integration_connections (partner_type, partner_key, operation_key);
CREATE INDEX IF NOT EXISTS idx_integration_jobs_created_at
    ON integration_jobs (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_integration_audit_logs_tenant_created_at
    ON integration_audit_logs (tenant_id, created_at DESC);

-- Seed default partner connections (DB-only config source)
INSERT INTO integration_connections (
    partner_type,
    partner_key,
    operation_key,
    base_url,
    endpoint_path,
    http_method,
    auth_type,
    auth_config_json,
    headers_json,
    enabled,
    timeout_ms,
    retry_max,
    tls_insecure,
    created_at,
    updated_at
)
VALUES
    (
        'PROVIDER',
        'tammi',
        'exchange',
        'https://miniapp.iot-platform.io.vn',
        '/api/v1/mini-app/oauth/user-info',
        'POST',
        'NONE',
        '{"register_vendor":"zy"}',
        '{}',
        TRUE,
        10000,
        3,
        FALSE,
        NOW(),
        NOW()
    ),
    (
        'VENDOR',
        'zy',
        'register',
        'https://app.newgenjsc.com',
        '/app/assign/over/user/tempRegister',
        'POST',
        'NONE',
        '{}',
        '{}',
        TRUE,
        10000,
        5,
        FALSE,
        NOW(),
        NOW()
    ),
    (
        'VENDOR',
        'zy',
        'health',
        'https://app.newgenjsc.com',
        '/app/user/login',
        'POST',
        'NONE',
        '{"phone":"","password":""}',
        '{}',
        TRUE,
        10000,
        3,
        FALSE,
        NOW(),
        NOW()
    )
ON CONFLICT (partner_type, partner_key, operation_key) DO NOTHING;
