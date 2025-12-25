# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 🚨 IMPORTANT: Documentation Updates

**ALWAYS UPDATE README.md** when:
- Adding new services or infrastructure components
- Changing port numbers or service URLs
- Adding new Make commands or scripts
- Modifying setup procedures
- Adding new test accounts or test data
- Changing authentication methods
- Adding new dependencies or requirements
- Creating new API endpoints

**Remember**: The README is the first thing developers see. Keep it accurate and up-to-date!

## Commands

### Development
```bash
# Start local development environment
docker-compose up -d

# Run all services locally
./gradlew bootRun --parallel

# Run specific service
./gradlew :services:api-gateway:bootRun
./gradlew :services:payments-orchestrator:bootRun
./gradlew :services:ledger-service:bootRun
./gradlew :services:fake-bank-simulator:bootRun

# Database migrations
./gradlew flywayMigrate
./gradlew flywayInfo

# Generate migration from schema changes
./gradlew generateMigration
```

### Testing
```bash
# Run all tests
./gradlew test

# Run integration tests with TestContainers
./gradlew integrationTest

# Run specific service tests
./gradlew :services:payments-orchestrator:test

# Run with coverage
./gradlew test jacocoTestReport
```

### Build & Package
```bash
# Build all services
./gradlew build

# Build Docker images
./gradlew buildDockerImage

# Package for deployment
./gradlew distTar
```

### Code Quality
```bash
# Kotlin linting
./gradlew ktlintCheck

# Fix lint issues
./gradlew ktlintFormat

# Security scanning
./gradlew dependencyCheckAnalyze
```

## Architecture

APEX is a cross-border payment rail infrastructure that enables instant USD↔CAD transfers between financial institutions, similar to FedNow or SWIFT messaging but with built-in FX conversion and instant settlement.

### Service Architecture
- **API Gateway**: Public REST APIs for external integrations, OAuth2 authentication
- **Payments Orchestrator**: Core payment processing logic, coordinates transfers across services
- **Ledger Service**: Double-entry bookkeeping, balance management, settlement tracking
- **FX Service**: Real-time FX quotes, rate locking, currency conversion
- **Compliance Service**: KYC/AML checks, sanctions screening, transaction monitoring
- **Fake Bank Simulator**: Development-only service that simulates ACH/EFT responses

### Technology Stack
- **Backend**: Kotlin + Spring Boot 3.x + Arrow (functional programming)
- **Database**: PostgreSQL (primary data) + Redis (caching, rate limiting, sessions)
- **ORM**: Jetbrains Exposed with automatic migration generation
- **Messaging**: WebClient for HTTP, webhooks for async notifications
- **Infrastructure**: Kubernetes + Docker, Prometheus monitoring, Jaeger tracing
- **Testing**: TestContainers for integration tests, MockK for unit tests

### Data Model
Financial institutions connect as "participants" with certificate-based authentication. The system maintains:
- **Liquidity Pools**: USD and CAD pools for instant settlement
- **Ledger Entries**: Double-entry accounting for all money movements
- **Transfer States**: created → authorized → posted → completed/failed
- **Compliance Records**: KYC profiles, transaction monitoring, sanctions checks

### Payment Flow
1. Institution requests FX quote (optional but recommended)
2. Institution submits transfer request (pacs.008 style messaging)
3. System validates participant, destination, and compliance rules
4. Liquidity check and FX conversion
5. Instant internal settlement using pooled funds
6. External settlement via ACH (US) or EFT (Canada)
7. Webhook notifications for status updates

### Key Design Patterns
- **Railway-Oriented Programming**: Using Arrow's Either for error handling
- **Event Sourcing**: All state changes captured as immutable events
- **Optimistic Locking**: Version fields on balance tables to prevent race conditions
- **Circuit Breakers**: Resilience patterns for external service calls
- **Idempotency**: All POST operations support idempotency keys

### Environment Configuration
- **Development**: Use docker-compose.yml for local development
- **Testing**: TestContainers spin up isolated environments
- **Production**: Kubernetes with Istio service mesh for mTLS

### Critical Business Rules
- All transfers must maintain double-entry bookkeeping integrity
- FX quotes expire after 2-5 minutes and must be locked during transfers
- Liquidity pools require minimum thresholds (auto-rebalancing triggers)
- Returns/reversals must be processed within regulatory timeframes
- Certificate-based authentication required for all rail participants