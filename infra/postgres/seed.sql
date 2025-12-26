-- =============================================================================
-- APEX Payment Rail - Seed Data for Development
-- =============================================================================

-- =============================================================================
-- Test Participants (Financial Institutions)
-- =============================================================================

INSERT INTO participants (participant_id, institution_name, institution_type, country, api_key_hash, kyb_status, risk_score, daily_limit_cents, monthly_limit_cents, status) VALUES
-- Banks
('PART_CHASE_US', 'Chase Bank (Test)', 'bank', 'US', '$2a$10$YourHashedApiKey1', 'approved', 20, 100000000, 1000000000, 'active'),
('PART_WELLS_US', 'Wells Fargo (Test)', 'bank', 'US', '$2a$10$YourHashedApiKey2', 'approved', 25, 100000000, 1000000000, 'active'),
('PART_TD_CA', 'TD Bank Canada (Test)', 'bank', 'CA', '$2a$10$YourHashedApiKey3', 'approved', 20, 100000000, 1000000000, 'active'),
('PART_RBC_CA', 'RBC Royal Bank (Test)', 'bank', 'CA', '$2a$10$YourHashedApiKey4', 'approved', 25, 100000000, 1000000000, 'active'),

-- Fintech Platforms
('PART_STRIPE', 'Stripe (Test)', 'payment_processor', 'US', '$2a$10$YourHashedApiKey5', 'approved', 15, 500000000, 5000000000, 'active'),
('PART_SQUARE', 'Square (Test)', 'payment_processor', 'US', '$2a$10$YourHashedApiKey6', 'approved', 18, 300000000, 3000000000, 'active'),
('PART_PAYPAL', 'PayPal (Test)', 'payment_processor', 'US', '$2a$10$YourHashedApiKey7', 'approved', 15, 500000000, 5000000000, 'active'),

-- Payroll Companies
('PART_RIPPLING', 'Rippling (Test)', 'platform', 'US', '$2a$10$YourHashedApiKey8', 'approved', 10, 200000000, 2000000000, 'active'),
('PART_GUSTO', 'Gusto (Test)', 'platform', 'US', '$2a$10$YourHashedApiKey9', 'approved', 12, 150000000, 1500000000, 'active'),
('PART_ADP', 'ADP (Test)', 'platform', 'US', '$2a$10$YourHashedApiKey10', 'approved', 10, 300000000, 3000000000, 'active'),

-- Marketplaces
('PART_SHOPIFY', 'Shopify (Test)', 'platform', 'CA', '$2a$10$YourHashedApiKey11', 'approved', 8, 1000000000, 10000000000, 'active'),
('PART_AMAZON', 'Amazon Marketplace (Test)', 'platform', 'US', '$2a$10$YourHashedApiKey12', 'approved', 5, 2000000000, 20000000000, 'active'),
('PART_ETSY', 'Etsy (Test)', 'platform', 'US', '$2a$10$YourHashedApiKey13', 'approved', 15, 100000000, 1000000000, 'active'),

-- Test/Demo Accounts
('PART_DEMO', 'Demo Institution', 'fintech', 'US', '$2a$10$DemoHashedApiKey', 'approved', 50, 10000000, 100000000, 'active'),
('PART_TEST', 'Test Institution', 'fintech', 'CA', '$2a$10$TestHashedApiKey', 'pending', 50, 5000000, 50000000, 'pending_approval');

-- =============================================================================
-- Internal Accounts
-- =============================================================================

-- Liquidity Pool Accounts
INSERT INTO accounts (external_id, participant_id, account_type, account_name, currency, country) VALUES
('POOL_USD_US_PRIMARY', NULL, 'liquidity_pool', 'USD Primary Liquidity Pool', 'USD', 'US'),
('POOL_CAD_CA_PRIMARY', NULL, 'liquidity_pool', 'CAD Primary Liquidity Pool', 'CAD', 'CA'),
('POOL_USD_US_RESERVE', NULL, 'liquidity_pool', 'USD Reserve Pool', 'USD', 'US'),
('POOL_CAD_CA_RESERVE', NULL, 'liquidity_pool', 'CAD Reserve Pool', 'CAD', 'CA');

-- Operational Accounts
INSERT INTO accounts (external_id, participant_id, account_type, account_name, currency, country) VALUES
('OPS_FEE_REVENUE_USD', NULL, 'revenue', 'Fee Revenue USD', 'USD', 'US'),
('OPS_FEE_REVENUE_CAD', NULL, 'revenue', 'Fee Revenue CAD', 'CAD', 'CA'),
('OPS_FX_REVENUE_USD', NULL, 'revenue', 'FX Revenue USD', 'USD', 'US'),
('OPS_FX_EXPENSE_USD', NULL, 'operational', 'FX Expense USD', 'USD', 'US');

-- Platform Balance Accounts (for each participant)
INSERT INTO accounts (external_id, participant_id, account_type, account_name, currency, country)
SELECT
    'BALANCE_' || p.participant_id || '_USD',
    p.id,
    'platform_balance',
    p.institution_name || ' USD Balance',
    'USD',
    'US'
FROM participants p
WHERE p.institution_type IN ('payment_processor', 'platform');

INSERT INTO accounts (external_id, participant_id, account_type, account_name, currency, country)
SELECT
    'BALANCE_' || p.participant_id || '_CAD',
    p.id,
    'platform_balance',
    p.institution_name || ' CAD Balance',
    'CAD',
    'CA'
FROM participants p
WHERE p.institution_type IN ('payment_processor', 'platform');

-- =============================================================================
-- Initial Balances
-- =============================================================================

-- Platform balances for testing
INSERT INTO balances (account_id, currency, available_balance_cents, pending_balance_cents, reserved_balance_cents)
SELECT
    a.id,
    a.currency,
    CASE
        WHEN a.external_id LIKE '%STRIPE%' THEN 10000000  -- $100,000
        WHEN a.external_id LIKE '%SHOPIFY%' THEN 20000000  -- $200,000
        WHEN a.external_id LIKE '%RIPPLING%' THEN 5000000  -- $50,000
        ELSE 1000000  -- $10,000 default
    END,
    0,
    0
FROM accounts a
WHERE a.account_type = 'platform_balance';

-- =============================================================================
-- Liquidity Pools
-- =============================================================================

INSERT INTO liquidity_pools (currency, country, pool_type, available_balance_cents, reserved_balance_cents, min_threshold_cents, max_threshold_cents, target_balance_cents) VALUES
('USD', 'US', 'primary', 500000000, 0, 100000000, 2000000000, 1000000000),  -- $5M available, target $10M
('CAD', 'CA', 'primary', 650000000, 0, 130000000, 2600000000, 1300000000),  -- CAD $6.5M available, target $13M
('USD', 'US', 'reserve', 200000000, 0, 50000000, 500000000, 250000000),     -- $2M reserve
('CAD', 'CA', 'reserve', 260000000, 0, 65000000, 650000000, 325000000);     -- CAD $2.6M reserve

-- =============================================================================
-- Fake Bank Test Accounts - US Banks
-- =============================================================================

-- Chase Test Accounts (US)
INSERT INTO fake_bank_accounts (account_number, routing_number, account_holder_name, balance_cents, currency, country, bank_name, behavior) VALUES
-- Normal accounts with various balances
('1234567890', '021000021', 'John Smith', 10000000, 'USD', 'US', 'Chase', 'normal'),
('1234567891', '021000021', 'Jane Doe', 5000000, 'USD', 'US', 'Chase', 'normal'),
('1234567892', '021000021', 'Acme Corp', 50000000, 'USD', 'US', 'Chase', 'normal'),
('1234567893', '021000021', 'Tech Startup Inc', 2500000, 'USD', 'US', 'Chase', 'normal'),
('1234567894', '021000021', 'Global Traders LLC', 100000000, 'USD', 'US', 'Chase', 'normal'),

-- Problem accounts for testing
('9999990001', '021000021', 'NSF Test Account', 100, 'USD', 'US', 'Chase', 'always_nsf'),
('9999990002', '021000021', 'Slow Processing Account', 5000000, 'USD', 'US', 'Chase', 'slow'),
('9999990003', '021000021', 'Random Returns Account', 10000000, 'USD', 'US', 'Chase', 'random_returns'),
('9999990004', '021000021', 'Timeout Test Account', 5000000, 'USD', 'US', 'Chase', 'timeout'),
('9999990005', '021000021', 'Closed Account', 0, 'USD', 'US', 'Chase', 'normal');

-- Update specific behaviors
UPDATE fake_bank_accounts SET account_status = 'closed' WHERE account_number = '9999990005';
UPDATE fake_bank_accounts SET return_probability = 0.3 WHERE account_number = '9999990003';
UPDATE fake_bank_accounts SET processing_delay_ms = 5000 WHERE account_number = '9999990002';

-- Wells Fargo Test Accounts (US)
INSERT INTO fake_bank_accounts (account_number, routing_number, account_holder_name, balance_cents, currency, country, bank_name, behavior) VALUES
('2234567890', '121042882', 'Robert Johnson', 15000000, 'USD', 'US', 'Wells Fargo', 'normal'),
('2234567891', '121042882', 'Sarah Williams', 7500000, 'USD', 'US', 'Wells Fargo', 'normal'),
('2234567892', '121042882', 'Enterprise Solutions', 75000000, 'USD', 'US', 'Wells Fargo', 'normal'),
('2234567893', '121042882', 'Small Business Co', 3500000, 'USD', 'US', 'Wells Fargo', 'normal'),
('2234567894', '121042882', 'International Corp', 200000000, 'USD', 'US', 'Wells Fargo', 'normal');

-- Generate 40 more US test accounts
INSERT INTO fake_bank_accounts (account_number, routing_number, account_holder_name, balance_cents, currency, country, bank_name, behavior)
SELECT
    '10' || LPAD(generate_series::text, 8, '0'),
    CASE WHEN generate_series % 2 = 0 THEN '021000021' ELSE '121042882' END,
    'Test User ' || generate_series,
    (random() * 10000000 + 100000)::bigint,  -- Random balance between $1,000 and $100,000
    'USD',
    'US',
    CASE WHEN generate_series % 2 = 0 THEN 'Chase' ELSE 'Wells Fargo' END,
    'normal'
FROM generate_series(1, 40);

-- =============================================================================
-- Fake Bank Test Accounts - Canadian Banks
-- =============================================================================

-- TD Bank Test Accounts (Canada)
INSERT INTO fake_bank_accounts (account_number, routing_number, account_holder_name, balance_cents, currency, country, bank_name, behavior) VALUES
('8765432100', '00012345', 'Pierre Leblanc', 13000000, 'CAD', 'CA', 'TD Bank', 'normal'),
('8765432101', '00012345', 'Marie Tremblay', 6500000, 'CAD', 'CA', 'TD Bank', 'normal'),
('8765432102', '00012345', 'Maple Enterprises Ltd', 65000000, 'CAD', 'CA', 'TD Bank', 'normal'),
('8765432103', '00012345', 'Northern Lights Inc', 3250000, 'CAD', 'CA', 'TD Bank', 'normal'),
('8765432104', '00012345', 'Canadian Global Corp', 130000000, 'CAD', 'CA', 'TD Bank', 'normal'),

-- Problem accounts for testing
('9999990101', '00012345', 'CAD NSF Test', 100, 'CAD', 'CA', 'TD Bank', 'always_nsf'),
('9999990102', '00012345', 'CAD Slow Account', 6500000, 'CAD', 'CA', 'TD Bank', 'slow'),
('9999990103', '00012345', 'CAD Returns Account', 13000000, 'CAD', 'CA', 'TD Bank', 'random_returns');

-- RBC Test Accounts (Canada)
INSERT INTO fake_bank_accounts (account_number, routing_number, account_holder_name, balance_cents, currency, country, bank_name, behavior) VALUES
('7765432100', '00067890', 'Jean Dupont', 19500000, 'CAD', 'CA', 'RBC', 'normal'),
('7765432101', '00067890', 'Sophie Martin', 9750000, 'CAD', 'CA', 'RBC', 'normal'),
('7765432102', '00067890', 'Beaver Industries', 97500000, 'CAD', 'CA', 'RBC', 'normal'),
('7765432103', '00067890', 'Prairie Tech', 4875000, 'CAD', 'CA', 'RBC', 'normal'),
('7765432104', '00067890', 'Atlantic Shipping', 260000000, 'CAD', 'CA', 'RBC', 'normal');

-- Generate 40 more Canadian test accounts
INSERT INTO fake_bank_accounts (account_number, routing_number, account_holder_name, balance_cents, currency, country, bank_name, behavior)
SELECT
    '20' || LPAD(generate_series::text, 8, '0'),
    CASE WHEN generate_series % 2 = 0 THEN '00012345' ELSE '00067890' END,
    'Canadian Test User ' || generate_series,
    (random() * 13000000 + 130000)::bigint,  -- Random balance between CAD $1,300 and $130,000
    'CAD',
    'CA',
    CASE WHEN generate_series % 2 = 0 THEN 'TD Bank' ELSE 'RBC' END,
    'normal'
FROM generate_series(1, 40);

-- =============================================================================
-- Test Transfers (Historical Data for Analytics)
-- =============================================================================

-- We'll add some historical transfers later when services are running

-- =============================================================================
-- Webhook Subscriptions (for test participants)
-- =============================================================================

INSERT INTO webhook_subscriptions (client_id, endpoint_url, secret_key, event_types)
SELECT
    p.id,
    'http://localhost:8085/webhooks/' || p.participant_id,
    encode(gen_random_bytes(32), 'hex'),
    ARRAY['transfer.created', 'transfer.completed', 'transfer.failed']
FROM participants p
WHERE p.status = 'active'
LIMIT 5;

-- =============================================================================
-- Summary Output
-- =============================================================================

DO $$
BEGIN
    RAISE NOTICE '=============================================================================';
    RAISE NOTICE 'APEX Test Data Seeded Successfully';
    RAISE NOTICE '=============================================================================';
    RAISE NOTICE 'Participants: % institutions created', (SELECT COUNT(*) FROM participants);
    RAISE NOTICE 'Accounts: % accounts created', (SELECT COUNT(*) FROM accounts);
    RAISE NOTICE 'Liquidity Pools: % pools with $% USD and CAD $% available',
        (SELECT COUNT(*) FROM liquidity_pools),
        (SELECT SUM(available_balance_cents)/100 FROM liquidity_pools WHERE currency = 'USD'),
        (SELECT SUM(available_balance_cents)/100 FROM liquidity_pools WHERE currency = 'CAD');
    RAISE NOTICE 'Fake Bank Accounts: % US accounts, % Canadian accounts',
        (SELECT COUNT(*) FROM fake_bank_accounts WHERE country = 'US'),
        (SELECT COUNT(*) FROM fake_bank_accounts WHERE country = 'CA');
    RAISE NOTICE '=============================================================================';
END $$;