# APEX Database Migration Strategy

## Overview

APEX uses **Flyway** for database schema management. Each service owns and manages its own database schema through versioned migration files.

## Architecture Principles

1. **Service-Owned Schema**: Each service manages its own tables via Flyway migrations
2. **Schema + Seed Separation**: Schema in migrations (`V*.sql`), seed data in `data.sql`
3. **Environment-Controlled Seeding**: `data.sql` only runs in dev (controlled by `SQL_INIT_MODE`)
4. **No PostgreSQL Enum Types**: Use `VARCHAR` for enum-like fields (simpler migrations)

## File Locations

```
apex/
├── infra/postgres/
│   ├── create-multiple-dbs.sh     # Creates apex, apex_test databases
│   └── 01-extensions.sql          # PostgreSQL extensions (uuid-ossp, pgcrypto)
│
├── apps/orchestrator/src/main/resources/
│   ├── db/migration/
│   │   ├── V1__baseline_schema.sql  # Core tables
│   │   └── V2__fix_existing_schema.sql  # Fixes for legacy DBs
│   └── data.sql                   # Test participant + API key (dev only)
│
├── apps/fake-banks/src/main/resources/
│   ├── db/migration/
│   │   └── V1__baseline_schema.sql  # fake_bank_accounts table
│   └── data.sql                   # Test bank accounts (dev only)
│
└── apps/treasury/src/main/resources/
    └── data.sql                   # Liquidity pools (dev only)
```

## How It Works

### Fresh Installation

1. PostgreSQL container starts
2. `create-multiple-dbs.sh` creates databases (apex, apex_test)
3. `01-extensions.sql` enables extensions (uuid-ossp, pgcrypto)
4. Services start, Flyway runs migrations (`V1*.sql`, `V2*.sql`, ...)
5. `data.sql` seeds test data (if `SQL_INIT_MODE=always`)

### Existing Database

1. Flyway detects existing schema
2. Only runs migrations not yet applied
3. `V2__fix_existing_schema.sql` handles legacy schema fixes

## Environment Configuration

### Development (Docker)

```yaml
environment:
  SQL_INIT_MODE: "always"  # Seeds data.sql
  JPA_DDL_AUTO: "validate" # Validates schema against entities
```

### Production

```yaml
environment:
  SQL_INIT_MODE: "never"   # NO seeding
  JPA_DDL_AUTO: "validate" # Validates schema
  FLYWAY_ENABLED: "true"   # Runs migrations
```

## Adding New Schema Changes

### 1. Create a New Migration File

```sql
-- apps/orchestrator/src/main/resources/db/migration/V3__add_new_feature.sql

-- Add your schema changes here
ALTER TABLE transfers ADD COLUMN new_field VARCHAR(255);
CREATE INDEX idx_transfers_new_field ON transfers(new_field);
```

### 2. Naming Convention

- Format: `V{version}__{description}.sql`
- Use underscores, not dashes: `V3__add_audit_fields.sql`
- Version must be sequential

### 3. Best Practices

- **Always use IF EXISTS/IF NOT EXISTS** for idempotent migrations
- **Never modify existing migrations** - create new ones
- **Test on fresh DB** before committing

## Service-Specific Details

### Orchestrator Service

Manages: `participants`, `api_keys`, `transfers`, `saga_steps`, `webhook_subscriptions`, `webhook_events`, `webhook_deliveries`, `compliance_checks`, `fx_quotes`, `settlements`, `audit_log`

```yaml
spring:
  flyway:
    enabled: ${FLYWAY_ENABLED:true}
    baseline-on-migrate: true
  sql:
    init:
      mode: ${SQL_INIT_MODE:always}
```

### Fake Banks Service

Manages: `fake_bank_accounts`

This is a **development-only** service. In production, APEX connects to real bank APIs.

### Treasury Service

Manages: `liquidity_pools`, `reservations`, `pool_transactions`

Uses `data.sql` to seed initial USD, CAD, EUR pools in development.

### Other Services (Ledger, FX, Compliance)

Currently use `ddl-auto: update` (Hibernate-managed schema). May migrate to Flyway in future.

## Troubleshooting

### "Migration checksum mismatch"

A migration file was modified after it was applied.

```bash
# Check which migrations have been applied
docker exec apex-postgres psql -U apex_user -d apex \
  -c "SELECT * FROM flyway_schema_history;"

# Fix: DO NOT modify migrations. Create a new one.
```

### "Schema validation failed"

Entity doesn't match database schema.

```bash
# See what Hibernate expects
docker logs apex-orchestrator 2>&1 | grep -i "schema"

# Fix: Create a migration to align DB with entity
```

### "data.sql not running"

Check `SQL_INIT_MODE` environment variable.

```bash
docker exec apex-orchestrator printenv | grep SQL_INIT_MODE
# Should be "always" in dev, "never" in prod
```

## Best Practices Summary

| Do | Don't |
|---|---|
| Create new migration files | Modify existing migrations |
| Use VARCHAR for enums | Use PostgreSQL enum types |
| Put seed data in data.sql | Put seed data in migrations |
| Use IF EXISTS/NOT EXISTS | Assume tables exist |
| Test on fresh database | Only test on existing data |
| Document schema changes | Make undocumented changes |
