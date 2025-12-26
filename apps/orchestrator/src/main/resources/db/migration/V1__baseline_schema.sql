-- =============================================================================
-- APEX Payment Rail - Baseline Database Schema
-- Version: V1
-- Description: Initial schema creation for all APEX tables
-- IMPORTANT: This schema must match Kotlin entity definitions exactly
-- =============================================================================

-- Enable UUID extension if not exists
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- =============================================================================
-- PARTICIPANTS (API Customers)
-- =============================================================================
CREATE TABLE IF NOT EXISTS participants (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    tier VARCHAR(50) NOT NULL DEFAULT 'STANDARD',
    daily_volume_limit DECIMAL(19, 4) DEFAULT 100000.00,
    monthly_volume_limit DECIMAL(19, 4) DEFAULT 1000000.00,
    webhook_url VARCHAR(1024),
    webhook_secret VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_participants_email ON participants(email);
CREATE INDEX IF NOT EXISTS idx_participants_status ON participants(status);

-- =============================================================================
-- API KEYS
-- =============================================================================
CREATE TABLE IF NOT EXISTS api_keys (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    participant_id UUID NOT NULL REFERENCES participants(id),
    key_hash VARCHAR(255) NOT NULL,
    key_prefix VARCHAR(20) NOT NULL,
    name VARCHAR(255),
    scopes TEXT[],
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    environment VARCHAR(20) NOT NULL DEFAULT 'SANDBOX',
    last_used_at TIMESTAMP WITH TIME ZONE,
    expires_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    revoked_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_api_keys_participant ON api_keys(participant_id);
CREATE INDEX IF NOT EXISTS idx_api_keys_key_prefix ON api_keys(key_prefix);
CREATE INDEX IF NOT EXISTS idx_api_keys_status ON api_keys(status);

-- =============================================================================
-- TRANSFERS (Must match Transfer.kt entity exactly)
-- =============================================================================
CREATE TABLE IF NOT EXISTS transfers (
    -- Primary key
    transfer_id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    
    -- Participant reference
    participant_id UUID NOT NULL REFERENCES participants(id),
    
    -- Idempotency
    idempotency_key VARCHAR(255) UNIQUE,
    
    -- Currency and amounts (VARCHAR for currencies, DECIMAL for amounts)
    source_currency VARCHAR(3) NOT NULL,
    destination_currency VARCHAR(3) NOT NULL,
    source_amount DECIMAL(19, 4) NOT NULL,
    destination_amount DECIMAL(19, 4),
    fx_rate DECIMAL(19, 8),
    
    -- Status and direction (VARCHAR for enum types)
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    direction VARCHAR(50) NOT NULL,
    
    -- Reference and description
    reference VARCHAR(255) NOT NULL,
    description VARCHAR(255),
    
    -- Source account (embedded AccountDetails)
    account_number VARCHAR(255) NOT NULL,
    routing_number VARCHAR(255) NOT NULL,
    account_name VARCHAR(255),
    bank_name VARCHAR(255),
    account_type VARCHAR(255),
    
    -- Destination account (embedded AccountDetails with overrides)
    dest_account_number VARCHAR(255),
    dest_routing_number VARCHAR(255),
    dest_account_name VARCHAR(255),
    dest_bank_name VARCHAR(255),
    dest_account_type VARCHAR(255),
    
    -- External references
    compliance_check_id UUID,
    ledger_transaction_id UUID,
    source_bank_reference VARCHAR(255),
    destination_bank_reference VARCHAR(255),
    
    -- Webhook and metadata
    webhook_url VARCHAR(255),
    failure_reason VARCHAR(255),
    metadata TEXT, -- Using TEXT for JSON storage (Hibernate maps jsonb to String)
    
    -- Timestamps
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_transfers_participant ON transfers(participant_id);
CREATE INDEX IF NOT EXISTS idx_transfers_status ON transfers(status);
CREATE INDEX IF NOT EXISTS idx_transfers_created_at ON transfers(created_at);
CREATE INDEX IF NOT EXISTS idx_transfers_idempotency ON transfers(idempotency_key);

-- =============================================================================
-- SAGA STEPS (Must match SagaStep.kt entity exactly)
-- =============================================================================
CREATE TABLE IF NOT EXISTS saga_steps (
    id BIGSERIAL PRIMARY KEY,
    transfer_id UUID NOT NULL REFERENCES transfers(transfer_id),
    step_name VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    started_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    completed_at TIMESTAMP WITH TIME ZONE,
    error_message TEXT,
    retry_count INT DEFAULT 0,
    compensation_data TEXT -- Using TEXT for JSON storage
);

CREATE INDEX IF NOT EXISTS idx_saga_steps_transfer ON saga_steps(transfer_id);
CREATE INDEX IF NOT EXISTS idx_saga_steps_status ON saga_steps(status);

-- =============================================================================
-- WEBHOOKS (Must match WebhookSubscription.kt entity exactly)
-- Uses @ElementCollection for events, so needs a separate join table
-- =============================================================================
CREATE TABLE IF NOT EXISTS webhook_subscriptions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    participant_id UUID NOT NULL REFERENCES participants(id),
    url VARCHAR(2048) NOT NULL,
    secret VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    failure_count INT NOT NULL DEFAULT 0,
    last_delivery_at TIMESTAMP WITH TIME ZONE,
    last_failure_at TIMESTAMP WITH TIME ZONE,
    last_failure_reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_webhook_subscriptions_participant ON webhook_subscriptions(participant_id);
CREATE INDEX IF NOT EXISTS idx_webhook_subscriptions_status ON webhook_subscriptions(status);

-- ElementCollection join table for webhook events
CREATE TABLE IF NOT EXISTS webhook_events (
    webhook_id UUID NOT NULL REFERENCES webhook_subscriptions(id) ON DELETE CASCADE,
    event_type VARCHAR(255) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_webhook_events_webhook ON webhook_events(webhook_id);

-- =============================================================================
-- WEBHOOK DELIVERIES (Must match WebhookDelivery.kt entity exactly)
-- =============================================================================
CREATE TABLE IF NOT EXISTS webhook_deliveries (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    webhook_id UUID NOT NULL REFERENCES webhook_subscriptions(id) ON DELETE CASCADE,
    event_type VARCHAR(255) NOT NULL,
    transfer_id UUID NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    response_code INT,
    response_body TEXT,
    delivered_at TIMESTAMP WITH TIME ZONE,
    next_retry_at TIMESTAMP WITH TIME ZONE,
    last_error TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_webhook_deliveries_webhook ON webhook_deliveries(webhook_id);
CREATE INDEX IF NOT EXISTS idx_webhook_deliveries_status ON webhook_deliveries(status);
CREATE INDEX IF NOT EXISTS idx_webhook_deliveries_next_retry ON webhook_deliveries(next_retry_at) WHERE status = 'PENDING';

-- =============================================================================
-- COMPLIANCE CHECKS
-- =============================================================================
CREATE TABLE IF NOT EXISTS compliance_checks (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    transfer_id UUID REFERENCES transfers(transfer_id),
    check_type VARCHAR(100) NOT NULL,
    status VARCHAR(50) NOT NULL,
    risk_score INT,
    risk_level VARCHAR(20),
    flags TEXT[],
    details TEXT, -- JSON stored as TEXT
    reviewer_id UUID,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    review_notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_compliance_checks_transfer ON compliance_checks(transfer_id);
CREATE INDEX IF NOT EXISTS idx_compliance_checks_status ON compliance_checks(status);

-- =============================================================================
-- FX QUOTES
-- =============================================================================
CREATE TABLE IF NOT EXISTS fx_quotes (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    quote_id VARCHAR(50) NOT NULL UNIQUE,
    source_currency VARCHAR(3) NOT NULL,
    target_currency VARCHAR(3) NOT NULL,
    source_amount DECIMAL(19, 4) NOT NULL,
    target_amount DECIMAL(19, 4) NOT NULL,
    rate DECIMAL(18, 8) NOT NULL,
    provider VARCHAR(50),
    provider_quote_id VARCHAR(100),
    spread_bps INT DEFAULT 0,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    accepted_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_fx_quotes_quote_id ON fx_quotes(quote_id);
CREATE INDEX IF NOT EXISTS idx_fx_quotes_status ON fx_quotes(status);

-- =============================================================================
-- SETTLEMENTS
-- =============================================================================
CREATE TABLE IF NOT EXISTS settlements (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    transfer_id UUID NOT NULL REFERENCES transfers(transfer_id),
    leg VARCHAR(10) NOT NULL,
    bank_name VARCHAR(100),
    bank_transaction_id VARCHAR(100),
    amount DECIMAL(19, 4) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    rail VARCHAR(50),
    submitted_at TIMESTAMP WITH TIME ZONE,
    settled_at TIMESTAMP WITH TIME ZONE,
    return_code VARCHAR(10),
    return_reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_settlements_transfer ON settlements(transfer_id);
CREATE INDEX IF NOT EXISTS idx_settlements_status ON settlements(status);

-- =============================================================================
-- AUDIT LOG
-- =============================================================================
CREATE TABLE IF NOT EXISTS audit_log (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    entity_type VARCHAR(100) NOT NULL,
    entity_id UUID NOT NULL,
    action VARCHAR(100) NOT NULL,
    actor_type VARCHAR(50),
    actor_id VARCHAR(255),
    old_value TEXT,
    new_value TEXT,
    metadata TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_audit_log_entity ON audit_log(entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_audit_log_created ON audit_log(created_at);

-- =============================================================================
-- SEED DATA - Test Participant and API Key (for development)
-- In production, participants/keys are created via admin API
-- =============================================================================

-- Create a default test participant with consistent UUID
INSERT INTO participants (id, name, email, status, tier)
VALUES (
    '00000000-0000-0000-0000-000000000001',
    'Test Participant',
    'test@apex.local',
    'ACTIVE',
    'STANDARD'
) ON CONFLICT (email) DO NOTHING;

-- Create a test API key for development
-- Note: key_prefix 'test_' is what the CLI uses for API key validation
INSERT INTO api_keys (id, participant_id, key_hash, key_prefix, name, scopes, status, environment)
VALUES (
    '00000000-0000-0000-0000-000000000002',
    '00000000-0000-0000-0000-000000000001',
    'hashed_test_key_123',  -- In production, this would be properly hashed
    'test_',                -- Key prefix used by CLI for validation
    'Default Test Key',     -- Human readable name
    ARRAY['transfers:read', 'transfers:write', 'quotes:read', 'webhooks:manage'],
    'ACTIVE',
    'SANDBOX'
) ON CONFLICT DO NOTHING;
