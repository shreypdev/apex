-- =============================================================================
-- APEX Payment Rail - Fix Existing Schema
-- Version: V2
-- Description: Fixes schema mismatches for databases created before proper migrations.
--
-- WHEN THIS RUNS:
-- - Fresh install: V1 creates correct schema, V2 runs but most operations are no-ops
-- - Existing install: V1 was baseline, V2 fixes schema mismatches from old init.sql
--
-- This migration is IDEMPOTENT - safe to run multiple times.
-- It uses IF EXISTS/IF NOT EXISTS checks throughout.
-- =============================================================================

-- =============================================================================
-- FIX TRANSFERS TABLE
-- The original table may have enum types and different column names
-- =============================================================================

-- Drop legacy columns if they exist (from old schema)
DO $$ 
BEGIN
    -- Make legacy columns nullable if they exist
    IF EXISTS (SELECT 1 FROM information_schema.columns 
               WHERE table_name = 'transfers' AND column_name = 'client_id') THEN
        EXECUTE 'ALTER TABLE transfers ALTER COLUMN client_id DROP NOT NULL';
    END IF;
    
    IF EXISTS (SELECT 1 FROM information_schema.columns 
               WHERE table_name = 'transfers' AND column_name = 'source_amount_cents') THEN
        EXECUTE 'ALTER TABLE transfers ALTER COLUMN source_amount_cents DROP NOT NULL';
    END IF;
    
    IF EXISTS (SELECT 1 FROM information_schema.columns 
               WHERE table_name = 'transfers' AND column_name = 'destination_amount_cents') THEN
        EXECUTE 'ALTER TABLE transfers ALTER COLUMN destination_amount_cents DROP NOT NULL';
    END IF;
END $$;

-- Convert enum types to VARCHAR if they exist
DO $$
BEGIN
    -- Check if source_currency is an enum type and convert to VARCHAR
    IF EXISTS (
        SELECT 1 FROM information_schema.columns c
        JOIN pg_type t ON c.udt_name = t.typname
        WHERE c.table_name = 'transfers' 
        AND c.column_name = 'source_currency'
        AND t.typtype = 'e'
    ) THEN
        EXECUTE 'ALTER TABLE transfers ALTER COLUMN source_currency TYPE VARCHAR(3) USING source_currency::text';
    END IF;
    
    -- Check if destination_currency is an enum type and convert to VARCHAR
    IF EXISTS (
        SELECT 1 FROM information_schema.columns c
        JOIN pg_type t ON c.udt_name = t.typname
        WHERE c.table_name = 'transfers' 
        AND c.column_name = 'destination_currency'
        AND t.typtype = 'e'
    ) THEN
        EXECUTE 'ALTER TABLE transfers ALTER COLUMN destination_currency TYPE VARCHAR(3) USING destination_currency::text';
    END IF;
    
    -- Check if status is an enum type and convert to VARCHAR
    IF EXISTS (
        SELECT 1 FROM information_schema.columns c
        JOIN pg_type t ON c.udt_name = t.typname
        WHERE c.table_name = 'transfers' 
        AND c.column_name = 'status'
        AND t.typtype = 'e'
    ) THEN
        EXECUTE 'ALTER TABLE transfers ALTER COLUMN status TYPE VARCHAR(50) USING status::text';
    END IF;
END $$;

-- Convert JSONB columns to TEXT if needed (Hibernate maps String to TEXT not JSONB)
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'transfers' 
        AND column_name = 'metadata'
        AND data_type = 'jsonb'
    ) THEN
        EXECUTE 'ALTER TABLE transfers ALTER COLUMN metadata TYPE TEXT USING metadata::text';
    END IF;
END $$;

-- Add missing columns if they don't exist
DO $$
BEGIN
    -- Add source_amount if missing (entity uses this, not source_amount_cents)
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'transfers' AND column_name = 'source_amount') THEN
        EXECUTE 'ALTER TABLE transfers ADD COLUMN source_amount DECIMAL(19, 4)';
        -- Copy from _cents column if it exists
        IF EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'transfers' AND column_name = 'source_amount_cents') THEN
            EXECUTE 'UPDATE transfers SET source_amount = source_amount_cents / 100.0 WHERE source_amount IS NULL';
        END IF;
    END IF;
    
    -- Add destination_amount if missing
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'transfers' AND column_name = 'destination_amount') THEN
        EXECUTE 'ALTER TABLE transfers ADD COLUMN destination_amount DECIMAL(19, 4)';
        IF EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'transfers' AND column_name = 'destination_amount_cents') THEN
            EXECUTE 'UPDATE transfers SET destination_amount = destination_amount_cents / 100.0 WHERE destination_amount IS NULL';
        END IF;
    END IF;
    
    -- Add participant_id if missing (entity uses this, not client_id)
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'transfers' AND column_name = 'participant_id') THEN
        EXECUTE 'ALTER TABLE transfers ADD COLUMN participant_id UUID';
        -- Copy from client_id if it exists
        IF EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name = 'transfers' AND column_name = 'client_id') THEN
            EXECUTE 'UPDATE transfers SET participant_id = client_id WHERE participant_id IS NULL';
        END IF;
    END IF;
END $$;

-- =============================================================================
-- ENSURE WEBHOOK TABLES EXIST (matching entity exactly)
-- =============================================================================
CREATE TABLE IF NOT EXISTS webhook_subscriptions (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    participant_id UUID NOT NULL,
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

-- ElementCollection join table for webhook events
CREATE TABLE IF NOT EXISTS webhook_events (
    webhook_id UUID NOT NULL,
    event_type VARCHAR(255) NOT NULL
);

CREATE TABLE IF NOT EXISTS webhook_deliveries (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    webhook_id UUID NOT NULL,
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

-- Create indexes if they don't exist
CREATE INDEX IF NOT EXISTS idx_webhook_subscriptions_participant ON webhook_subscriptions(participant_id);
CREATE INDEX IF NOT EXISTS idx_webhook_events_webhook ON webhook_events(webhook_id);
CREATE INDEX IF NOT EXISTS idx_webhook_deliveries_webhook ON webhook_deliveries(webhook_id);
CREATE INDEX IF NOT EXISTS idx_webhook_deliveries_status ON webhook_deliveries(status);

-- =============================================================================
-- FIX FOREIGN KEY CONSTRAINTS FOR CASCADE DELETE
-- =============================================================================
DO $$
BEGIN
    -- Fix webhook_deliveries FK to cascade on delete
    IF EXISTS (SELECT 1 FROM information_schema.table_constraints 
               WHERE constraint_name = 'webhook_deliveries_webhook_id_fkey' 
               AND table_name = 'webhook_deliveries') THEN
        EXECUTE 'ALTER TABLE webhook_deliveries DROP CONSTRAINT webhook_deliveries_webhook_id_fkey';
    END IF;
    
    EXECUTE 'ALTER TABLE webhook_deliveries ADD CONSTRAINT webhook_deliveries_webhook_id_fkey 
             FOREIGN KEY (webhook_id) REFERENCES webhook_subscriptions(id) ON DELETE CASCADE';
EXCEPTION WHEN others THEN
    NULL; -- Ignore if constraint doesn't exist
END $$;

DO $$
BEGIN
    -- Fix webhook_events FK to cascade on delete
    IF EXISTS (SELECT 1 FROM information_schema.table_constraints 
               WHERE constraint_name = 'webhook_events_webhook_id_fkey' 
               AND table_name = 'webhook_events') THEN
        EXECUTE 'ALTER TABLE webhook_events DROP CONSTRAINT webhook_events_webhook_id_fkey';
    END IF;
    
    EXECUTE 'ALTER TABLE webhook_events ADD CONSTRAINT webhook_events_webhook_id_fkey 
             FOREIGN KEY (webhook_id) REFERENCES webhook_subscriptions(id) ON DELETE CASCADE';
EXCEPTION WHEN others THEN
    NULL; -- Ignore if constraint doesn't exist
END $$;

-- =============================================================================
-- FIX FX_QUOTES TABLE - Add missing columns
-- =============================================================================
ALTER TABLE fx_quotes ADD COLUMN IF NOT EXISTS fee_amount DECIMAL(18,2) DEFAULT 0;
ALTER TABLE fx_quotes ADD COLUMN IF NOT EXISTS fee_currency VARCHAR(10);
ALTER TABLE fx_quotes ADD COLUMN IF NOT EXISTS transfer_id UUID;

-- =============================================================================
-- FIX COMPLIANCE_CHECKS FK - Remove transfer_id FK constraint
-- =============================================================================
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.table_constraints 
               WHERE constraint_name = 'compliance_checks_transfer_id_fkey' 
               AND table_name = 'compliance_checks') THEN
        EXECUTE 'ALTER TABLE compliance_checks DROP CONSTRAINT compliance_checks_transfer_id_fkey';
    END IF;
EXCEPTION WHEN others THEN
    NULL; -- Ignore if constraint doesn't exist
END $$;

-- =============================================================================
-- ENSURE SAGA_STEPS TABLE EXISTS
-- =============================================================================
CREATE TABLE IF NOT EXISTS saga_steps (
    id BIGSERIAL PRIMARY KEY,
    transfer_id UUID NOT NULL,
    step_name VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    started_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    completed_at TIMESTAMP WITH TIME ZONE,
    error_message TEXT,
    retry_count INT DEFAULT 0,
    compensation_data TEXT
);

CREATE INDEX IF NOT EXISTS idx_saga_steps_transfer ON saga_steps(transfer_id);
CREATE INDEX IF NOT EXISTS idx_saga_steps_status ON saga_steps(status);

-- =============================================================================
-- NOTE: Test data is now seeded via data.sql (controlled by SQL_INIT_MODE)
-- NOTE: Fake bank accounts are managed by apps/fake-banks (not orchestrator)
-- =============================================================================
