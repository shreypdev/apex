-- =============================================================================
-- APEX Payment Rail - Baseline Database Schema
-- Version: V1
-- Description: Initial schema creation for all APEX tables
-- =============================================================================

-- =============================================================================
-- PARTICIPANTS (API Customers)
-- =============================================================================
CREATE TABLE IF NOT EXISTS participants (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    tier VARCHAR(50) NOT NULL DEFAULT 'STANDARD',
    daily_volume_limit_cents BIGINT DEFAULT 10000000, -- $100,000
    monthly_volume_limit_cents BIGINT DEFAULT 100000000, -- $1,000,000
    webhook_url VARCHAR(1024),
    webhook_secret VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_participants_email ON participants(email);
CREATE INDEX idx_participants_status ON participants(status);

-- =============================================================================
-- API KEYS
-- =============================================================================
CREATE TABLE IF NOT EXISTS api_keys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    participant_id UUID NOT NULL REFERENCES participants(id),
    key_hash VARCHAR(255) NOT NULL,
    key_prefix VARCHAR(20) NOT NULL, -- e.g., "apex_live_" or "apex_test_"
    name VARCHAR(255),
    scopes TEXT[], -- Array of scopes
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    environment VARCHAR(20) NOT NULL DEFAULT 'LIVE', -- LIVE or SANDBOX
    last_used_at TIMESTAMP WITH TIME ZONE,
    expires_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    revoked_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_api_keys_participant ON api_keys(participant_id);
CREATE INDEX idx_api_keys_key_prefix ON api_keys(key_prefix);
CREATE INDEX idx_api_keys_status ON api_keys(status);

-- =============================================================================
-- TRANSFERS
-- =============================================================================
CREATE TABLE IF NOT EXISTS transfers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transfer_id VARCHAR(50) NOT NULL UNIQUE,
    participant_id UUID REFERENCES participants(id),
    idempotency_key VARCHAR(255),
    
    -- Source details
    source_account_number VARCHAR(50) NOT NULL,
    source_routing_number VARCHAR(50) NOT NULL,
    source_currency VARCHAR(3) NOT NULL,
    source_amount_cents BIGINT NOT NULL,
    
    -- Destination details
    destination_account_number VARCHAR(50) NOT NULL,
    destination_routing_number VARCHAR(50) NOT NULL,
    destination_currency VARCHAR(3) NOT NULL,
    destination_amount_cents BIGINT NOT NULL,
    
    -- FX details
    fx_rate DECIMAL(18, 8),
    fx_quote_id UUID,
    spread_amount_cents BIGINT DEFAULT 0,
    
    -- Status
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    status_reason TEXT,
    
    -- Metadata
    reference VARCHAR(255),
    purpose VARCHAR(100),
    metadata JSONB,
    
    -- Saga state
    saga_state VARCHAR(50),
    completed_steps TEXT[],
    
    -- Timestamps
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    completed_at TIMESTAMP WITH TIME ZONE,
    
    -- Unique constraint for idempotency
    UNIQUE(participant_id, idempotency_key)
);

CREATE INDEX idx_transfers_transfer_id ON transfers(transfer_id);
CREATE INDEX idx_transfers_participant ON transfers(participant_id);
CREATE INDEX idx_transfers_status ON transfers(status);
CREATE INDEX idx_transfers_created_at ON transfers(created_at);
CREATE INDEX idx_transfers_idempotency ON transfers(participant_id, idempotency_key);

-- =============================================================================
-- TRANSFER EVENTS (Saga Steps)
-- =============================================================================
CREATE TABLE IF NOT EXISTS transfer_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transfer_id UUID NOT NULL REFERENCES transfers(id),
    event_type VARCHAR(100) NOT NULL,
    step_name VARCHAR(100),
    status VARCHAR(50) NOT NULL,
    payload JSONB,
    error_message TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_transfer_events_transfer ON transfer_events(transfer_id);
CREATE INDEX idx_transfer_events_type ON transfer_events(event_type);
CREATE INDEX idx_transfer_events_created ON transfer_events(created_at);

-- =============================================================================
-- WEBHOOKS
-- =============================================================================
CREATE TABLE IF NOT EXISTS webhooks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    participant_id UUID NOT NULL REFERENCES participants(id),
    url VARCHAR(1024) NOT NULL,
    secret VARCHAR(255) NOT NULL,
    events TEXT[] NOT NULL, -- Array of event types to subscribe to
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    failure_count INT DEFAULT 0,
    last_success_at TIMESTAMP WITH TIME ZONE,
    last_failure_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_webhooks_participant ON webhooks(participant_id);
CREATE INDEX idx_webhooks_status ON webhooks(status);

-- =============================================================================
-- WEBHOOK DELIVERIES
-- =============================================================================
CREATE TABLE IF NOT EXISTS webhook_deliveries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    webhook_id UUID NOT NULL REFERENCES webhooks(id),
    transfer_id UUID REFERENCES transfers(id),
    event_type VARCHAR(100) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    attempt_count INT DEFAULT 0,
    next_retry_at TIMESTAMP WITH TIME ZONE,
    response_status INT,
    response_body TEXT,
    error_message TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    delivered_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_webhook_deliveries_webhook ON webhook_deliveries(webhook_id);
CREATE INDEX idx_webhook_deliveries_status ON webhook_deliveries(status);
CREATE INDEX idx_webhook_deliveries_next_retry ON webhook_deliveries(next_retry_at) WHERE status = 'PENDING';

-- =============================================================================
-- COMPLIANCE CHECKS
-- =============================================================================
CREATE TABLE IF NOT EXISTS compliance_checks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transfer_id UUID REFERENCES transfers(id),
    check_type VARCHAR(100) NOT NULL, -- SANCTIONS, AML, VELOCITY, COUNTRY
    status VARCHAR(50) NOT NULL, -- PASSED, FAILED, PENDING_REVIEW, MANUAL_APPROVED
    risk_score INT,
    risk_level VARCHAR(20), -- LOW, MEDIUM, HIGH, CRITICAL
    flags TEXT[],
    details JSONB,
    reviewer_id UUID,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    review_notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_compliance_checks_transfer ON compliance_checks(transfer_id);
CREATE INDEX idx_compliance_checks_status ON compliance_checks(status);
CREATE INDEX idx_compliance_checks_type ON compliance_checks(check_type);

-- =============================================================================
-- FX QUOTES
-- =============================================================================
CREATE TABLE IF NOT EXISTS fx_quotes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    quote_id VARCHAR(50) NOT NULL UNIQUE,
    source_currency VARCHAR(3) NOT NULL,
    target_currency VARCHAR(3) NOT NULL,
    source_amount_cents BIGINT NOT NULL,
    target_amount_cents BIGINT NOT NULL,
    rate DECIMAL(18, 8) NOT NULL,
    provider VARCHAR(50), -- WISE, CURRENCYCLOUD, MOCK
    provider_quote_id VARCHAR(100),
    spread_bps INT DEFAULT 0,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    accepted_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_fx_quotes_quote_id ON fx_quotes(quote_id);
CREATE INDEX idx_fx_quotes_status ON fx_quotes(status);
CREATE INDEX idx_fx_quotes_expires ON fx_quotes(expires_at) WHERE status = 'ACTIVE';

-- =============================================================================
-- SETTLEMENT TRACKING
-- =============================================================================
CREATE TABLE IF NOT EXISTS settlements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transfer_id UUID NOT NULL REFERENCES transfers(id),
    leg VARCHAR(10) NOT NULL, -- SOURCE or DESTINATION
    bank_name VARCHAR(100),
    bank_transaction_id VARCHAR(100),
    amount_cents BIGINT NOT NULL,
    currency VARCHAR(3) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    rail VARCHAR(50), -- ACH, FEDNOW, EFT, INTERAC
    submitted_at TIMESTAMP WITH TIME ZONE,
    settled_at TIMESTAMP WITH TIME ZONE,
    return_code VARCHAR(10),
    return_reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_settlements_transfer ON settlements(transfer_id);
CREATE INDEX idx_settlements_status ON settlements(status);
CREATE INDEX idx_settlements_bank_txn ON settlements(bank_transaction_id);

-- =============================================================================
-- IDEMPOTENCY TRACKING (backup to Redis)
-- =============================================================================
CREATE TABLE IF NOT EXISTS idempotency_keys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    key_hash VARCHAR(255) NOT NULL UNIQUE,
    participant_id UUID REFERENCES participants(id),
    response_status INT,
    response_body JSONB,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    expires_at TIMESTAMP WITH TIME ZONE DEFAULT NOW() + INTERVAL '24 hours'
);

CREATE INDEX idx_idempotency_key_hash ON idempotency_keys(key_hash);
CREATE INDEX idx_idempotency_expires ON idempotency_keys(expires_at);

-- =============================================================================
-- AUDIT LOG
-- =============================================================================
CREATE TABLE IF NOT EXISTS audit_log (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    entity_type VARCHAR(100) NOT NULL,
    entity_id UUID NOT NULL,
    action VARCHAR(100) NOT NULL,
    actor_type VARCHAR(50), -- SYSTEM, API_KEY, USER
    actor_id VARCHAR(255),
    old_value JSONB,
    new_value JSONB,
    metadata JSONB,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_audit_log_entity ON audit_log(entity_type, entity_id);
CREATE INDEX idx_audit_log_action ON audit_log(action);
CREATE INDEX idx_audit_log_created ON audit_log(created_at);

-- =============================================================================
-- Seed initial data
-- =============================================================================

-- Create a default test participant
INSERT INTO participants (id, name, email, status, tier)
VALUES (
    '00000000-0000-0000-0000-000000000001',
    'Test Participant',
    'test@apex.local',
    'ACTIVE',
    'STANDARD'
) ON CONFLICT (email) DO NOTHING;

-- Create a test API key (key: test_key_1234567890)
INSERT INTO api_keys (id, participant_id, key_hash, key_prefix, name, scopes, status, environment)
VALUES (
    '00000000-0000-0000-0000-000000000001',
    '00000000-0000-0000-0000-000000000001',
    'test_key_1234567890', -- In production, this would be hashed
    'test_',
    'Default Test Key',
    ARRAY['transfers:read', 'transfers:write', 'quotes:read', 'webhooks:manage'],
    'ACTIVE',
    'SANDBOX'
) ON CONFLICT DO NOTHING;

