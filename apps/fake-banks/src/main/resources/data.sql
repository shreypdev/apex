-- =============================================================================
-- Fake Bank Service - Test Account Seed Data
-- =============================================================================
-- This file ONLY runs in development/docker environments.
-- Controlled by SQL_INIT_MODE env var (set to 'never' in production).
-- 
-- These accounts simulate real bank accounts for testing various scenarios.
-- Using gen_random_uuid() for UUIDs (requires pgcrypto extension in 01-extensions.sql)
-- =============================================================================

-- =============================================================================
-- US BANK TEST ACCOUNTS
-- =============================================================================

-- Chase Normal Accounts (US)
-- All columns explicitly set to ensure data integrity
INSERT INTO fake_bank_accounts (id, account_number, routing_number, account_holder_name, balance_cents, currency, country, bank_name, behavior, account_status, return_probability, processing_delay_ms) VALUES
(gen_random_uuid(), '1234567890', '021000021', 'John Smith', 10000000, 'USD', 'US', 'Chase', 'normal', 'active', 0, 0),
(gen_random_uuid(), '1234567891', '021000021', 'Jane Doe', 5000000, 'USD', 'US', 'Chase', 'normal', 'active', 0, 0),
(gen_random_uuid(), '1234567892', '021000021', 'Acme Corp', 50000000, 'USD', 'US', 'Chase', 'normal', 'active', 0, 0),
(gen_random_uuid(), '1234567893', '021000021', 'Tech Startup Inc', 2500000, 'USD', 'US', 'Chase', 'normal', 'active', 0, 0),
(gen_random_uuid(), '1234567894', '021000021', 'Global Traders LLC', 100000000, 'USD', 'US', 'Chase', 'normal', 'active', 0, 0)
ON CONFLICT (account_number) DO NOTHING;

-- Chase Problem Accounts (US) - For edge case testing
INSERT INTO fake_bank_accounts (id, account_number, routing_number, account_holder_name, balance_cents, currency, country, bank_name, behavior, account_status, return_probability, processing_delay_ms) VALUES
(gen_random_uuid(), '9999990001', '021000021', 'NSF Test Account', 100, 'USD', 'US', 'Chase', 'always_nsf', 'active', 0, 0),
(gen_random_uuid(), '9999990002', '021000021', 'Slow Processing Account', 5000000, 'USD', 'US', 'Chase', 'slow', 'active', 0, 5000),
(gen_random_uuid(), '9999990003', '021000021', 'Random Returns Account', 10000000, 'USD', 'US', 'Chase', 'random_returns', 'active', 0.3, 0),
(gen_random_uuid(), '9999990004', '021000021', 'Timeout Test Account', 5000000, 'USD', 'US', 'Chase', 'timeout', 'active', 0, 0),
(gen_random_uuid(), '9999990005', '021000021', 'Closed Account', 0, 'USD', 'US', 'Chase', 'normal', 'closed', 0, 0)
ON CONFLICT (account_number) DO NOTHING;

-- Wells Fargo Accounts (US)
INSERT INTO fake_bank_accounts (id, account_number, routing_number, account_holder_name, balance_cents, currency, country, bank_name, behavior, account_status, return_probability, processing_delay_ms) VALUES
(gen_random_uuid(), '2234567890', '121042882', 'Robert Johnson', 15000000, 'USD', 'US', 'Wells Fargo', 'normal', 'active', 0, 0),
(gen_random_uuid(), '2234567891', '121042882', 'Sarah Williams', 7500000, 'USD', 'US', 'Wells Fargo', 'normal', 'active', 0, 0),
(gen_random_uuid(), '2234567892', '121042882', 'Enterprise Solutions', 75000000, 'USD', 'US', 'Wells Fargo', 'normal', 'active', 0, 0),
(gen_random_uuid(), '2234567893', '121042882', 'Small Business Co', 3500000, 'USD', 'US', 'Wells Fargo', 'normal', 'active', 0, 0),
(gen_random_uuid(), '2234567894', '121042882', 'International Corp', 200000000, 'USD', 'US', 'Wells Fargo', 'normal', 'active', 0, 0)
ON CONFLICT (account_number) DO NOTHING;

-- =============================================================================
-- CANADIAN BANK TEST ACCOUNTS
-- =============================================================================

-- TD Bank Normal Accounts (Canada)
INSERT INTO fake_bank_accounts (id, account_number, routing_number, account_holder_name, balance_cents, currency, country, bank_name, behavior, account_status, return_probability, processing_delay_ms) VALUES
(gen_random_uuid(), '8765432100', '00012345', 'Pierre Leblanc', 13000000, 'CAD', 'CA', 'TD Bank', 'normal', 'active', 0, 0),
(gen_random_uuid(), '8765432101', '00012345', 'Marie Tremblay', 6500000, 'CAD', 'CA', 'TD Bank', 'normal', 'active', 0, 0),
(gen_random_uuid(), '8765432102', '00012345', 'Maple Enterprises Ltd', 65000000, 'CAD', 'CA', 'TD Bank', 'normal', 'active', 0, 0),
(gen_random_uuid(), '8765432103', '00012345', 'Northern Lights Inc', 3250000, 'CAD', 'CA', 'TD Bank', 'normal', 'active', 0, 0),
(gen_random_uuid(), '8765432104', '00012345', 'Canadian Global Corp', 130000000, 'CAD', 'CA', 'TD Bank', 'normal', 'active', 0, 0)
ON CONFLICT (account_number) DO NOTHING;

-- TD Bank Problem Accounts (Canada) - For edge case testing
INSERT INTO fake_bank_accounts (id, account_number, routing_number, account_holder_name, balance_cents, currency, country, bank_name, behavior, account_status, return_probability, processing_delay_ms) VALUES
(gen_random_uuid(), '9999990101', '00012345', 'CAD NSF Test', 100, 'CAD', 'CA', 'TD Bank', 'always_nsf', 'active', 0, 0),
(gen_random_uuid(), '9999990102', '00012345', 'CAD Slow Account', 6500000, 'CAD', 'CA', 'TD Bank', 'slow', 'active', 0, 5000),
(gen_random_uuid(), '9999990103', '00012345', 'CAD Returns Account', 13000000, 'CAD', 'CA', 'TD Bank', 'random_returns', 'active', 0.3, 0)
ON CONFLICT (account_number) DO NOTHING;

-- RBC Accounts (Canada)
INSERT INTO fake_bank_accounts (id, account_number, routing_number, account_holder_name, balance_cents, currency, country, bank_name, behavior, account_status, return_probability, processing_delay_ms) VALUES
(gen_random_uuid(), '7765432100', '00067890', 'Jean Dupont', 19500000, 'CAD', 'CA', 'RBC', 'normal', 'active', 0, 0),
(gen_random_uuid(), '7765432101', '00067890', 'Sophie Martin', 9750000, 'CAD', 'CA', 'RBC', 'normal', 'active', 0, 0),
(gen_random_uuid(), '7765432102', '00067890', 'Beaver Industries', 97500000, 'CAD', 'CA', 'RBC', 'normal', 'active', 0, 0),
(gen_random_uuid(), '7765432103', '00067890', 'Prairie Tech', 4875000, 'CAD', 'CA', 'RBC', 'normal', 'active', 0, 0),
(gen_random_uuid(), '7765432104', '00067890', 'Atlantic Shipping', 260000000, 'CAD', 'CA', 'RBC', 'normal', 'active', 0, 0)
ON CONFLICT (account_number) DO NOTHING;

-- =============================================================================
-- GENERIC TEST ACCOUNTS (For CLI testing)
-- =============================================================================
INSERT INTO fake_bank_accounts (id, account_number, routing_number, account_holder_name, balance_cents, currency, country, bank_name, behavior, account_status, return_probability, processing_delay_ms) VALUES
(gen_random_uuid(), 'test-usd-account', '021000021', 'Test User USD', 100000000, 'USD', 'US', 'Fake US Bank', 'normal', 'active', 0, 0),
(gen_random_uuid(), 'test-cad-account', '00012345', 'Test User CAD', 100000000, 'CAD', 'CA', 'Fake CA Bank', 'normal', 'active', 0, 0)
ON CONFLICT (account_number) DO NOTHING;
