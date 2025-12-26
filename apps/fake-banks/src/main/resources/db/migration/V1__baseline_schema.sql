-- =============================================================================
-- Fake Bank Service - Baseline Database Schema
-- Version: V1
-- Description: Schema for fake bank accounts (development/testing only)
-- 
-- NOTE: This service only exists for development/testing. In production,
-- APEX connects to real bank APIs (Chase, TD Bank, etc.)
-- =============================================================================

-- Enable UUID extension
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- =============================================================================
-- FAKE BANK ACCOUNTS TABLE
-- Simulates real bank accounts for testing
-- =============================================================================
CREATE TABLE IF NOT EXISTS fake_bank_accounts (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    account_number VARCHAR(50) UNIQUE NOT NULL,
    routing_number VARCHAR(50) NOT NULL,
    account_holder_name VARCHAR(255) NOT NULL,
    balance_cents BIGINT NOT NULL DEFAULT 0,
    
    -- Using VARCHAR for enums (matches Kotlin EnumType.STRING)
    currency VARCHAR(3) NOT NULL,  -- USD, CAD, EUR, GBP
    country VARCHAR(3) NOT NULL,   -- US, CA, GB, EU
    
    bank_name VARCHAR(100),
    account_status VARCHAR(50) NOT NULL DEFAULT 'active',
    
    -- Behavior flags for test scenarios
    behavior VARCHAR(50) NOT NULL DEFAULT 'normal', -- normal, always_nsf, slow, random_returns, timeout
    return_probability DECIMAL(3,2) NOT NULL DEFAULT 0.0,
    processing_delay_ms INTEGER NOT NULL DEFAULT 0,
    
    -- Timestamps
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- Indexes for common queries
CREATE INDEX IF NOT EXISTS idx_fake_accounts_number ON fake_bank_accounts(account_number);
CREATE INDEX IF NOT EXISTS idx_fake_accounts_routing ON fake_bank_accounts(routing_number);
CREATE INDEX IF NOT EXISTS idx_fake_accounts_currency ON fake_bank_accounts(currency);
CREATE INDEX IF NOT EXISTS idx_fake_accounts_country ON fake_bank_accounts(country);

-- =============================================================================
-- NOTE: Seed data is in data.sql and only runs in dev environments
-- (controlled by SQL_INIT_MODE env var)
-- =============================================================================

