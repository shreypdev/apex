-- =============================================================================
-- Treasury Service - Seed Data
-- =============================================================================
-- This file creates initial liquidity pools for development/testing.
-- Spring Boot runs this after Hibernate creates tables (ddl-auto: update)
--
-- NOTE: In production, pools would be created via admin API calls
-- =============================================================================

-- Create USD pool with $5M initial balance
INSERT INTO liquidity_pools (id, currency, total_balance, available_balance, reserved_balance, min_balance, max_balance, status, created_at, updated_at, version)
VALUES (
    '00000000-0000-0000-0000-000000000011',
    'USD',
    5000000.0000,      -- $5M total
    5000000.0000,      -- $5M available
    0.0000,            -- $0 reserved
    100000.0000,       -- $100K min threshold
    10000000.0000,     -- $10M max
    'ACTIVE',
    NOW(),
    NOW(),
    0
) ON CONFLICT (currency) DO NOTHING;

-- Create CAD pool with CAD $6.5M initial balance
INSERT INTO liquidity_pools (id, currency, total_balance, available_balance, reserved_balance, min_balance, max_balance, status, created_at, updated_at, version)
VALUES (
    '00000000-0000-0000-0000-000000000012',
    'CAD',
    6500000.0000,      -- CAD $6.5M total
    6500000.0000,      -- CAD $6.5M available
    0.0000,            -- $0 reserved
    130000.0000,       -- CAD $130K min threshold
    13000000.0000,     -- CAD $13M max
    'ACTIVE',
    NOW(),
    NOW(),
    0
) ON CONFLICT (currency) DO NOTHING;

-- Create EUR pool (for future expansion)
INSERT INTO liquidity_pools (id, currency, total_balance, available_balance, reserved_balance, min_balance, max_balance, status, created_at, updated_at, version)
VALUES (
    '00000000-0000-0000-0000-000000000013',
    'EUR',
    1000000.0000,      -- €1M total
    1000000.0000,      -- €1M available
    0.0000,            -- €0 reserved
    50000.0000,        -- €50K min threshold
    5000000.0000,      -- €5M max
    'ACTIVE',
    NOW(),
    NOW(),
    0
) ON CONFLICT (currency) DO NOTHING;

