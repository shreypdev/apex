-- =============================================================================
-- APEX Payment Rail - PostgreSQL Extensions
-- =============================================================================
-- This file only ensures required PostgreSQL extensions are available.
-- 
-- SCHEMA MANAGEMENT:
-- - Each service manages its own schema via Flyway (apps/*/src/main/resources/db/migration/)
-- - This file just ensures extensions exist before services start
-- =============================================================================

-- Enable UUID extension
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Enable cryptographic functions
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- =============================================================================
-- END OF FILE
-- Schema creation is handled by each service's Flyway migrations.
-- =============================================================================
