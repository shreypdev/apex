-- =============================================================================
-- APEX Payment Rail Database Schema
-- Version: 1.0.0
-- =============================================================================

-- Enable extensions
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- =============================================================================
-- ENUM TYPES
-- =============================================================================

CREATE TYPE currency_code AS ENUM ('USD', 'CAD', 'EUR', 'GBP');
CREATE TYPE country_code AS ENUM ('US', 'CA', 'GB', 'EU');
CREATE TYPE transfer_status AS ENUM ('created', 'validated', 'processing', 'posted', 'settling', 'completed', 'failed', 'cancelled');
CREATE TYPE participant_type AS ENUM ('bank', 'fintech', 'platform', 'credit_union', 'payment_processor');
CREATE TYPE account_type AS ENUM ('platform_balance', 'bank_account', 'liquidity_pool', 'operational', 'revenue');
CREATE TYPE settlement_type AS ENUM ('ach', 'fednow', 'eft', 'interac', 'wire');
CREATE TYPE settlement_direction AS ENUM ('debit', 'credit');
CREATE TYPE settlement_status AS ENUM ('pending', 'initiated', 'confirmed', 'failed', 'returned');
CREATE TYPE reservation_status AS ENUM ('active', 'consumed', 'released', 'expired');
CREATE TYPE webhook_status AS ENUM ('active', 'inactive', 'suspended');
CREATE TYPE compliance_decision AS ENUM ('approved', 'rejected', 'manual_review');
CREATE TYPE risk_level AS ENUM ('low', 'medium', 'high', 'critical');

-- =============================================================================
-- PARTICIPANTS (Financial Institutions)
-- =============================================================================

CREATE TABLE participants (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    participant_id VARCHAR(255) UNIQUE NOT NULL,
    institution_name VARCHAR(255) NOT NULL,
    institution_type participant_type NOT NULL,
    country country_code NOT NULL,

    -- Authentication
    api_key_hash VARCHAR(255),
    certificate_thumbprint VARCHAR(255),
    oauth_client_id VARCHAR(255),
    oauth_client_secret_hash VARCHAR(255),

    -- Compliance
    kyb_status VARCHAR(50) DEFAULT 'pending',
    regulatory_licenses JSONB DEFAULT '[]',
    risk_score INTEGER DEFAULT 50,

    -- Limits
    daily_limit_cents BIGINT,
    monthly_limit_cents BIGINT,
    per_transfer_limit_cents BIGINT,

    -- Status
    status VARCHAR(50) DEFAULT 'pending_approval',
    onboarding_date DATE,
    approved_by UUID,
    approved_at TIMESTAMPTZ,

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW(),
    metadata JSONB DEFAULT '{}'
);

CREATE INDEX idx_participants_status ON participants(status);
CREATE INDEX idx_participants_type ON participants(institution_type);
CREATE INDEX idx_participants_country ON participants(country);

-- =============================================================================
-- ACCOUNTS (Internal Ledger Accounts)
-- =============================================================================

CREATE TABLE accounts (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    external_id VARCHAR(255) UNIQUE NOT NULL,
    participant_id UUID REFERENCES participants(id),

    -- Account details
    account_type account_type NOT NULL,
    account_name VARCHAR(255),
    currency currency_code NOT NULL,
    country country_code NOT NULL,

    -- Status
    status VARCHAR(50) DEFAULT 'active',

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW(),
    metadata JSONB DEFAULT '{}'
);

CREATE INDEX idx_accounts_participant ON accounts(participant_id);
CREATE INDEX idx_accounts_type ON accounts(account_type);
CREATE INDEX idx_accounts_currency ON accounts(currency);

-- =============================================================================
-- BALANCES (Account Balances with Optimistic Locking)
-- =============================================================================

CREATE TABLE balances (
    account_id UUID REFERENCES accounts(id),
    currency currency_code NOT NULL,

    -- Balance tracking
    available_balance_cents BIGINT DEFAULT 0,
    pending_balance_cents BIGINT DEFAULT 0,
    reserved_balance_cents BIGINT DEFAULT 0,

    -- Optimistic locking
    version BIGINT DEFAULT 1,
    updated_at TIMESTAMPTZ DEFAULT NOW(),

    PRIMARY KEY (account_id, currency),

    CONSTRAINT positive_balances CHECK (
        available_balance_cents >= 0 AND
        pending_balance_cents >= 0 AND
        reserved_balance_cents >= 0
    )
);

-- =============================================================================
-- FX QUOTES
-- =============================================================================

CREATE TABLE fx_quotes (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),

    -- Quote details
    from_currency currency_code NOT NULL,
    to_currency currency_code NOT NULL,
    source_amount_cents BIGINT NOT NULL,
    destination_amount_cents BIGINT NOT NULL,

    -- Rates
    mid_market_rate DECIMAL(10,6) NOT NULL,
    markup_bps INTEGER NOT NULL,
    customer_rate DECIMAL(10,6) NOT NULL,

    -- Validity
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    used_by_transfer_id UUID,

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    provider_rates JSONB
);

CREATE INDEX idx_quotes_expires ON fx_quotes(expires_at);
CREATE INDEX idx_quotes_used ON fx_quotes(used_at);

-- =============================================================================
-- TRANSFERS (Main Transaction Table)
-- =============================================================================

CREATE TABLE transfers (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    idempotency_key VARCHAR(255) UNIQUE NOT NULL,

    -- Participants
    client_id UUID NOT NULL REFERENCES participants(id),

    -- Amounts and currencies
    source_currency currency_code NOT NULL,
    destination_currency currency_code NOT NULL,
    source_amount_cents BIGINT NOT NULL,
    destination_amount_cents BIGINT NOT NULL,
    fee_cents BIGINT DEFAULT 0,

    -- Accounts
    source_account_id UUID REFERENCES accounts(id),
    destination_account_id UUID REFERENCES accounts(id),

    -- External account details (encrypted)
    source_external_account JSONB,
    destination_external_account JSONB,

    -- FX details
    quote_id UUID REFERENCES fx_quotes(id),
    applied_fx_rate DECIMAL(10,6),
    fx_markup_bps INTEGER,

    -- Status tracking
    status transfer_status DEFAULT 'created',
    status_updated_at TIMESTAMPTZ DEFAULT NOW(),

    -- Liquidity
    reservation_id UUID,

    -- Error handling
    error_code VARCHAR(100),
    error_message TEXT,
    retry_count INTEGER DEFAULT 0,

    -- Timestamps
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW(),
    posted_at TIMESTAMPTZ,
    settled_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    failed_at TIMESTAMPTZ,

    -- Business metadata
    purpose VARCHAR(100),
    reference VARCHAR(255),
    metadata JSONB DEFAULT '{}'
);

CREATE INDEX idx_transfers_client ON transfers(client_id);
CREATE INDEX idx_transfers_status ON transfers(status);
CREATE INDEX idx_transfers_created ON transfers(created_at);
CREATE INDEX idx_transfers_idempotency ON transfers(idempotency_key);

-- =============================================================================
-- LEDGER ENTRIES (Immutable, Append-Only)
-- =============================================================================

CREATE TABLE ledger_entries (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    sequence_number BIGSERIAL UNIQUE NOT NULL,
    entry_time TIMESTAMPTZ DEFAULT NOW(),

    -- Double-entry accounting
    debit_account_id UUID NOT NULL REFERENCES accounts(id),
    credit_account_id UUID NOT NULL REFERENCES accounts(id),

    -- Transaction details
    currency currency_code NOT NULL,
    amount_cents BIGINT NOT NULL CHECK (amount_cents > 0),
    fx_rate DECIMAL(10,6),

    -- Business context
    transfer_id UUID REFERENCES transfers(id),
    entry_type VARCHAR(50) NOT NULL,
    description TEXT,

    -- Audit & integrity
    checksum VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    metadata JSONB DEFAULT '{}'
);

CREATE INDEX idx_ledger_sequence ON ledger_entries(sequence_number);
CREATE INDEX idx_ledger_transfer ON ledger_entries(transfer_id);
CREATE INDEX idx_ledger_time ON ledger_entries(entry_time);
CREATE INDEX idx_ledger_accounts ON ledger_entries(debit_account_id, credit_account_id);

-- =============================================================================
-- LIQUIDITY POOLS
-- =============================================================================

CREATE TABLE liquidity_pools (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),

    -- Pool identification
    currency currency_code NOT NULL,
    country country_code NOT NULL,
    pool_type VARCHAR(50) DEFAULT 'primary',

    -- Balance tracking (cents)
    available_balance_cents BIGINT DEFAULT 0,
    reserved_balance_cents BIGINT DEFAULT 0,
    total_balance_cents BIGINT GENERATED ALWAYS AS
        (available_balance_cents + reserved_balance_cents) STORED,

    -- Thresholds
    min_threshold_cents BIGINT NOT NULL,
    max_threshold_cents BIGINT NOT NULL,
    target_balance_cents BIGINT NOT NULL,

    -- Status
    status VARCHAR(50) DEFAULT 'active',
    last_rebalance_at TIMESTAMPTZ,

    -- Optimistic locking
    version BIGINT DEFAULT 1,
    updated_at TIMESTAMPTZ DEFAULT NOW(),
    created_at TIMESTAMPTZ DEFAULT NOW(),

    -- Metadata
    metadata JSONB DEFAULT '{}',

    UNIQUE(currency, country, pool_type),
    CONSTRAINT valid_thresholds CHECK (
        min_threshold_cents < target_balance_cents AND
        target_balance_cents < max_threshold_cents
    )
);

-- =============================================================================
-- LIQUIDITY RESERVATIONS
-- =============================================================================

CREATE TABLE liquidity_reservations (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),

    -- Reservation details
    pool_id UUID NOT NULL REFERENCES liquidity_pools(id),
    transfer_id UUID NOT NULL REFERENCES transfers(id),

    -- Amount & timing
    reserved_amount_cents BIGINT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,

    -- Status tracking
    status reservation_status DEFAULT 'active',
    consumed_at TIMESTAMPTZ,
    released_at TIMESTAMPTZ,

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW(),

    UNIQUE(transfer_id)
);

CREATE INDEX idx_reservations_pool ON liquidity_reservations(pool_id);
CREATE INDEX idx_reservations_status ON liquidity_reservations(status);
CREATE INDEX idx_reservations_expires ON liquidity_reservations(expires_at);

-- =============================================================================
-- SETTLEMENTS
-- =============================================================================

CREATE TABLE settlements (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    transfer_id UUID NOT NULL REFERENCES transfers(id),

    -- Settlement details
    settlement_type settlement_type NOT NULL,
    direction settlement_direction NOT NULL,

    -- Bank details
    bank_reference VARCHAR(255),
    routing_number VARCHAR(50),
    account_number_hash VARCHAR(255),

    -- Amount
    currency currency_code NOT NULL,
    amount_cents BIGINT NOT NULL,

    -- Status tracking
    status settlement_status DEFAULT 'pending',
    initiated_at TIMESTAMPTZ DEFAULT NOW(),
    confirmed_at TIMESTAMPTZ,
    failed_at TIMESTAMPTZ,

    -- Error handling
    error_code VARCHAR(100),
    error_message TEXT,
    return_code VARCHAR(50),
    return_reason TEXT,

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW(),
    metadata JSONB DEFAULT '{}'
);

CREATE INDEX idx_settlements_transfer ON settlements(transfer_id);
CREATE INDEX idx_settlements_status ON settlements(status);
CREATE INDEX idx_settlements_initiated ON settlements(initiated_at);

-- =============================================================================
-- WEBHOOK SUBSCRIPTIONS
-- =============================================================================

CREATE TABLE webhook_subscriptions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    client_id UUID NOT NULL REFERENCES participants(id),

    -- Endpoint configuration
    endpoint_url TEXT NOT NULL,
    secret_key VARCHAR(255) NOT NULL,

    -- Event filtering
    event_types TEXT[] NOT NULL,

    -- Status
    status webhook_status DEFAULT 'active',
    consecutive_failures INTEGER DEFAULT 0,
    last_success_at TIMESTAMPTZ,
    last_failure_at TIMESTAMPTZ,

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_webhook_subs_client ON webhook_subscriptions(client_id);
CREATE INDEX idx_webhook_subs_status ON webhook_subscriptions(status);

-- =============================================================================
-- WEBHOOK DELIVERIES
-- =============================================================================

CREATE TABLE webhook_deliveries (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    subscription_id UUID REFERENCES webhook_subscriptions(id),

    -- Event details
    event_id UUID NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    payload JSONB NOT NULL,

    -- Delivery tracking
    attempts INTEGER DEFAULT 0,
    max_attempts INTEGER DEFAULT 10,
    next_attempt_at TIMESTAMPTZ,

    -- Response tracking
    last_response_status INTEGER,
    last_response_body TEXT,

    -- Success/failure
    delivered_at TIMESTAMPTZ,
    failed_permanently_at TIMESTAMPTZ,

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_webhook_del_subscription ON webhook_deliveries(subscription_id);
CREATE INDEX idx_webhook_del_next_attempt ON webhook_deliveries(next_attempt_at);
CREATE INDEX idx_webhook_del_delivered ON webhook_deliveries(delivered_at);

-- =============================================================================
-- COMPLIANCE EVENTS
-- =============================================================================

CREATE TABLE compliance_events (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),

    -- Event context
    participant_id UUID REFERENCES participants(id),
    transfer_id UUID REFERENCES transfers(id),

    -- Event details
    event_type VARCHAR(100) NOT NULL,
    severity risk_level NOT NULL,

    -- Screening results
    screening_provider VARCHAR(100),
    match_score DECIMAL(5,2),
    matched_entity TEXT,

    -- Decision
    decision compliance_decision,
    decision_reason TEXT,
    reviewed_by UUID,
    reviewed_at TIMESTAMPTZ,

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    details JSONB DEFAULT '{}'
);

CREATE INDEX idx_compliance_participant ON compliance_events(participant_id);
CREATE INDEX idx_compliance_transfer ON compliance_events(transfer_id);
CREATE INDEX idx_compliance_type ON compliance_events(event_type);
CREATE INDEX idx_compliance_created ON compliance_events(created_at);

-- =============================================================================
-- AUDIT LOG
-- =============================================================================

CREATE TABLE audit_log (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),

    -- Actor
    actor_type VARCHAR(50) NOT NULL,
    actor_id VARCHAR(255),

    -- Action
    action VARCHAR(100) NOT NULL,
    resource_type VARCHAR(50),
    resource_id VARCHAR(255),

    -- Details
    before_state JSONB,
    after_state JSONB,

    -- Context
    ip_address INET,
    user_agent TEXT,

    -- Timestamp
    created_at TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_audit_actor ON audit_log(actor_id);
CREATE INDEX idx_audit_resource ON audit_log(resource_type, resource_id);
CREATE INDEX idx_audit_created ON audit_log(created_at);

-- =============================================================================
-- FAKE BANK TEST ACCOUNTS (For Development)
-- =============================================================================

CREATE TABLE fake_bank_accounts (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    account_number VARCHAR(50) UNIQUE NOT NULL,
    routing_number VARCHAR(50) NOT NULL,
    account_holder_name VARCHAR(255) NOT NULL,
    balance_cents BIGINT DEFAULT 0,
    currency currency_code NOT NULL,
    country country_code NOT NULL,
    bank_name VARCHAR(100),
    account_status VARCHAR(50) DEFAULT 'active',
    behavior VARCHAR(50) DEFAULT 'normal', -- normal, always_nsf, slow, random_returns, timeout
    return_probability DECIMAL(3,2) DEFAULT 0.0,
    processing_delay_ms INTEGER DEFAULT 0,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW(),
    metadata JSONB DEFAULT '{}'
);

CREATE INDEX idx_fake_accounts_number ON fake_bank_accounts(account_number);
CREATE INDEX idx_fake_accounts_routing ON fake_bank_accounts(routing_number);