# APEX Payment Rail - Development Guide

## Project Overview

APEX is a cross-border payment rail for instant USD ↔ CAD transfers.

## Project Structure

```
apex/
├── apps/                    # Application services
│   ├── cli/                 # APEX CLI (TypeScript)
│   ├── orchestrator/        # Payment Orchestrator (Kotlin)
│   ├── ledger/              # Ledger Service (Kotlin)
│   ├── treasury/            # Treasury Service (Kotlin)
│   ├── fx/                  # FX Service (Kotlin)
│   ├── compliance/          # Compliance Service (Kotlin)
│   └── fake-banks/          # Test Bank Simulators (Kotlin)
├── infra/                   # Infrastructure configs
│   ├── postgres/            # Database schema
│   └── monitoring/          # Prometheus, Grafana
├── docs/                    # Documentation
├── docker-compose.yml       # All services
└── Taskfile.yml             # Task runner
```

## Key Commands

```bash
# Start all services
docker compose up -d

# Check health
apex health

# Run transfer test
apex test transfer

# View logs
docker compose logs -f
```

## Service Ports

| Service | Port |
|---------|------|
| Orchestrator | 8090 |
| Ledger | 8091 |
| Treasury | 8092 |
| FX | 8093 |
| Compliance | 8094 |
| Fake Bank US | 8181 |
| Fake Bank CA | 8182 |

## Technology Stack

- **Backend**: Kotlin, Spring Boot 3.2
- **CLI**: TypeScript, Node.js
- **Database**: PostgreSQL 15
- **Cache**: Redis 7
- **Messaging**: Kafka
- **Build**: Gradle 8.4

## Key Design Patterns

1. **Saga Pattern**: Transaction coordination with compensation
2. **Double-Entry Ledger**: Immutable financial records
3. **Optimistic Locking**: Concurrent balance updates
4. **Idempotency**: Safe retry with idempotency keys

## Development

```bash
# Build specific service
docker compose build ledger

# Restart service
docker compose restart ledger

# View service logs
docker compose logs -f ledger

# Database console
docker exec -it apex-postgres psql -U apex_user -d apex
```

## Testing

```bash
# Full test via CLI
apex test transfer

# Health check only
apex health

# Task runner
task test:transfer
```
