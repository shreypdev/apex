# APEX Payment Rail - Production Development TODO

> **Last Updated:** December 2024  
> **Status:** Phase 0 Complete, Starting Phase 1  
> **Target:** V1 Production MVP in 14-16 weeks

---

## 📊 Current Status Dashboard

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                        APEX PRODUCTION READINESS                             │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│  PHASE 0: Local Dev Environment     ████████████████████████████████ 100%   │
│  PHASE 0+: CLI Testing & Rules      ████████████████████████████████ 100%   │
│  PHASE 1: Core Production Features  ████████░░░░░░░░░░░░░░░░░░░░░░░░  25%   │
│  PHASE 2: Security & Stability      ████████░░░░░░░░░░░░░░░░░░░░░░░░  25%   │
│  PHASE 3: Bank Connectors           ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░   0%   │
│  PHASE 4: Developer Experience      ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░   0%   │
│  PHASE 5: Testing & QA              ████████░░░░░░░░░░░░░░░░░░░░░░░░  25%   │
│  PHASE 6: Production Hardening      ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░   0%   │
│                                                                              │
│  OVERALL PROGRESS: ████████░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░  27%   │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘
```

### What's Working Today ✅

| Component | Status | Notes |
|-----------|--------|-------|
| **Infrastructure** | ✅ Complete | Docker Compose with PostgreSQL, Redis, Kafka, Kong, Prometheus, Grafana, Jaeger |
| **Orchestrator Service** | ✅ Complete | Saga pattern, compensation logic, transfer state machine |
| **Ledger Service** | ✅ Complete | Double-entry accounting, balance tracking, transaction history |
| **Treasury Service** | ✅ Complete | Liquidity pools, reservations, deposit/withdrawal |
| **FX Service** | ⚠️ Placeholder | Quote generation works, but uses **hardcoded rates** (1.35 USD/CAD) |
| **Compliance Service** | ⚠️ Placeholder | Sanctions/AML/velocity checks work, but uses **local DB only** (no real screening) |
| **Fake Banks** | ✅ Complete | US (Chase) + CA (TD) simulators with accounts, transfers, returns |
| **CLI** | ✅ Complete | Interactive transfers, health checks, service management |
| **Transfer API** | ✅ Complete | Create, Get, List, Cancel, Events endpoints |
| **Idempotency** | ✅ Complete | Redis-based idempotency keys |
| **Webhook Delivery** | ✅ Complete | Full delivery system with signing, retries, and PostgreSQL storage |
| **API Authentication** | ⚠️ Placeholder | Only checks if key starts with `test_` |
| **CLI Test Suite** | ✅ Complete | `apex test all` - 42/42 tests passing (includes E2E webhook tests) |
| **Flyway Migrations** | ✅ Complete | Each service owns its schema via `db/migration/` |
| **WireMock Stubs** | ✅ Complete | Moved to `apps/cli/src/test-stubs/wiremock/` |
| **Project Rules** | ✅ Complete | `.cursorrules` defines development standards |
| **Infra Cleanup** | ✅ Complete | Minimal `infra/postgres/`, services own schemas |

### Critical Gaps for Production 🔴

| Gap | Impact | Effort | Priority |
|-----|--------|--------|----------|
| ~~Webhook Delivery~~ | ~~Customers can't receive transfer status updates~~ | ~~2 weeks~~ | **✅ DONE** |
| Real FX Integration | No live exchange rates | 2 weeks | **P0** |
| Real Compliance Screening | No actual sanctions/AML screening | 2-3 weeks | **P0** |
| Proper API Key Management | No secure authentication | 1-2 weeks | **P0** |
| Bank Connectors (ACH/EFT) | Can't move real money | 4-6 weeks | **P0** |
| OpenAPI Documentation | Customers can't integrate | 1 week | **P1** |
| Test Coverage | No confidence in reliability | 2-3 weeks | **P1** |
| ~~Database Migrations~~ | ~~Using `ddl-auto: update` (dangerous)~~ | ~~1 week~~ | **✅ DONE** |


---

## 🏗️ Phase 0: Local Development Environment ✅ COMPLETE

### Docker Infrastructure ✅
- [x] Create main `docker-compose.yml` with all services
  - [x] Setup PostgreSQL 15 container with init scripts
- [x] Setup Redis 7 container with persistence and password
  - [x] Setup Kafka + Zookeeper containers
- [x] Setup Kafka UI for debugging
- [x] Setup Jaeger container for distributed tracing
  - [x] Setup Prometheus + Grafana containers
- [x] Setup Kong API Gateway
- [x] Configure Docker networks (`apex-network`)
  - [x] Create volume mounts for data persistence
- [x] Add health checks to all services

### Database Setup ✅
- [x] Create `init.sql` with all table schemas
- [x] Create `seed-data.sql` with test accounts (100+ accounts)
- [x] Setup multiple databases (apex, apex_test)
- [x] Create test accounts for US (Chase) and CA (TD) banks

### Core Microservices ✅
- [x] **Orchestrator Service** (Port 8090)
  - [x] Transfer state machine (PENDING → PROCESSING → COMPLETED/FAILED)
  - [x] Saga orchestration with 5 steps
  - [x] Compensation logic for rollbacks
  - [x] Kafka event publishing
  - [x] Redis caching for transfers
  - [x] Idempotency key handling

- [x] **Ledger Service** (Port 8091)
  - [x] Double-entry accounting engine
  - [x] Account management (create, get, list)
  - [x] Balance tracking with optimistic locking
  - [x] Transfer and adjustment operations
  - [x] Transaction history with before/after balances
  - [x] Immutable ledger entries

- [x] **Treasury Service** (Port 8092)
  - [x] Liquidity pool management (USD, CAD)
  - [x] Reservation system with TTL expiry
  - [x] Reserve → Confirm/Release flow
  - [x] Pool health monitoring
  - [x] Deposit/withdrawal tracking
  - [x] Pool transaction history

- [x] **FX Service** (Port 8093)
  - [x] Quote generation with TTL (5 min expiry)
  - [x] Rate endpoint (bid/ask/spread)
  - [x] Quote acceptance and locking
  - [x] Currency conversion
  - [ ] ~~Real FX provider integration~~ (Phase 1)

- [x] **Compliance Service** (Port 8094)
  - [x] Sanctions screening (local database)
  - [x] AML pattern detection (structuring, large amounts)
  - [x] Velocity limit checking
  - [x] Country risk assessment
  - [x] PEP/KYC placeholder checks
  - [x] Fraud detection (IP tracking)
  - [x] Manual review workflow
  - [x] Risk scoring engine
  - [ ] ~~Real screening provider~~ (Phase 1)

- [x] **Fake Bank US** (Port 8181)
  - [x] Account listing and balance queries
  - [x] Debit/Credit operations
  - [x] Transfer simulation
  - [x] NSF and error scenarios
  - [x] Account behaviors (frozen, closed)

- [x] **Fake Bank CA** (Port 8182)
  - [x] Same capabilities as US bank
  - [x] CAD currency support

### CLI Tooling ✅
- [x] `apex setup` - Environment setup
- [x] `apex health` - Service health checks
- [x] `apex transfer` - Interactive transfers
- [x] `apex services` - Service management (up/down/logs)
- [x] `apex db` - Database operations
- [x] `apex test` - Automated testing

### Documentation ✅
- [x] Comprehensive README.md with architecture diagrams
- [x] Real-world transaction flow documentation
- [x] Revenue model explanation
- [x] API examples

### Remaining from Phase 0 (Low Priority)
- [x] Setup Flyway database migrations
- [x] Create `.env.local` template (`env.local.example`)
- [ ] Configure local SSL certificates
- [x] Setup WireMock stubs for FX providers
  - [ ] Setup MailHog for email testing
- [x] Configure pre-commit hooks (`.pre-commit-config.yaml`)

### CLI Test Infrastructure ✅ (Added December 2024)
- [x] Create comprehensive test framework with TestRunner class
- [x] Add `apex test health` - Test service health
- [x] Add `apex test banks` - Test bank services
- [x] Add `apex test ledger` - Test ledger service
- [x] Add `apex test treasury` - Test treasury service
- [x] Add `apex test fx` - Test FX service
- [x] Add `apex test compliance` - Test compliance service
- [x] Add `apex test transfer` - Test end-to-end transfer flow
- [x] Add `apex test cuj` - Run all Critical User Journey tests
- [x] Add `apex test all` - Run ALL tests (comprehensive regression)
- [x] Add `apex test quick` - Run quick smoke tests
- [x] Add proper PASS/FAIL output formatting
- [x] Add service availability checking before tests

### Project Rules ✅ (Added December 2024)
- [x] Create `.cursorrules` project rules file
- [x] Document all service ports and URLs
- [x] Document testing standards and CUJs
- [x] Document commit message format

---

## 🔴 Phase 1: Core Production Features (Weeks 1-4)

> **Goal:** Replace all placeholders with real integrations

### 1.1 Webhook Delivery System ✅ COMPLETE
**Current State:** Full webhook delivery system implemented  
**Effort:** 2 weeks → **Completed December 2024**

- [x] **Webhook Consumer Service**
  - [x] Create Kafka consumer for `transfers` topic (`WebhookEventConsumer.kt`)
  - [x] Fetch webhook config from database by participant
  - [x] Implement HTTP delivery with configurable timeout (30s)
  - [x] Add retry logic (exponential backoff: 1min, 5min, 30min, 2hr, 24hr)
  - [x] Circuit breaker - disable webhook after 10 consecutive failures
  - [ ] Dead-letter queue for failed deliveries (future enhancement)

- [x] **Webhook Signing**
  - [x] Generate HMAC-SHA256 signature for payloads
  - [x] Add `X-APEX-Signature` header (format: `t={timestamp},v1={signature}`)
  - [x] Add `X-APEX-Timestamp` header for replay protection
  - [x] Add `X-APEX-Delivery-ID` and `X-APEX-Event` headers
  - [x] Signature verification helper method in `WebhookDeliveryService`

- [x] **Webhook Management**
  - [x] Migrate webhook storage to PostgreSQL (`webhook_subscriptions`, `webhook_deliveries` tables)
  - [x] Add webhook status tracking (ACTIVE, PAUSED, DISABLED, PENDING)
  - [x] Create webhook test endpoint (`POST /api/v1/webhooks/{id}/test`)
  - [x] Add delivery logs and history (`GET /api/v1/webhooks/{id}/deliveries`)
  - [x] Webhook secret generation (`whsec_` prefix)
  - [ ] Webhook secret rotation (future enhancement)

- [x] **Event Types**
  - [x] `transfer.created`
  - [x] `transfer.processing`
  - [x] `transfer.completed`
  - [x] `transfer.failed`
  - [x] `transfer.cancelled`
  - [x] `compliance.review_required`

- [x] **CLI Tests** (9 tests)
  - [x] List supported event types
  - [x] Create webhook subscription
  - [x] List webhooks
  - [x] Get webhook details
  - [x] Get delivery history
  - [x] Send test webhook
  - [x] Delete webhook
  - [x] Verify deletion
  - [x] Signature format verification

### 1.2 API Key Management 🔴 CRITICAL
**Current State:** Only checks if key starts with `test_`  
**Effort:** 1-2 weeks

- [ ] **Participant Database**
  - [ ] Create `participants` table (id, name, status, tier, limits)
  - [ ] Create `api_keys` table (key_hash, participant_id, scopes, expires_at)
  - [ ] Add rate limit columns (requests_per_minute, daily_volume)
  - [ ] Create participant onboarding flow

- [ ] **Key Generation**
  - [ ] Generate secure API keys (`apex_live_` and `apex_test_` prefixes)
  - [ ] Store only hashed keys (bcrypt or SHA-256)
  - [ ] Support key rotation without downtime
  - [ ] Implement key revocation

- [ ] **Key Validation**
  - [ ] Validate key hash against database
  - [ ] Check key expiration
  - [ ] Verify participant status (active, suspended)
  - [ ] Enforce rate limits per key
  - [ ] Cache validated keys in Redis (5 min TTL)

- [ ] **Scopes & Permissions**
  - [ ] `transfers:read` - View transfers
  - [ ] `transfers:write` - Create/cancel transfers
  - [ ] `quotes:read` - Get FX quotes
  - [ ] `webhooks:manage` - Configure webhooks
  - [ ] `accounts:read` - View account balances

### 1.3 Real FX Integration 🔴 CRITICAL
**Current State:** Hardcoded 1.35 USD/CAD rate  
**Effort:** 2 weeks

- [ ] **FX Provider Abstraction**
  - [ ] Create `FxProvider` interface
  - [ ] Implement `WiseFxProvider` (primary)
  - [ ] Implement `CurrencyCloudFxProvider` (backup)
  - [ ] Implement `MockFxProvider` (testing)
  - [ ] Add provider health checks

- [ ] **Rate Aggregation**
  - [ ] Fetch rates from multiple providers
  - [ ] Select best rate for customer
  - [ ] Apply markup/spread (configurable per participant tier)
  - [ ] Cache rates in Redis (30 second TTL)
  - [ ] Handle provider failures gracefully

- [ ] **Quote Improvements**
  - [ ] Lock rate at quote creation
  - [ ] Shorter TTL for volatile markets (2 min)
  - [ ] Add quote audit trail
  - [ ] Track quote acceptance rate (analytics)

- [ ] **P&L Tracking**
  - [ ] Record spread revenue per transfer
  - [ ] Track FX provider costs
  - [ ] Generate daily P&L reports

### 1.4 Real Compliance Screening 🔴 CRITICAL
**Current State:** Local database only, no real screening  
**Effort:** 2-3 weeks

- [ ] **Provider Integration**
  - [ ] Integrate ComplyAdvantage API (primary)
  - [ ] Implement Dow Jones Factiva (backup)
  - [ ] Add provider failover logic
  - [ ] Cache screening results (24 hour TTL)

- [ ] **Screening Improvements**
  - [ ] Real-time OFAC list checking
  - [ ] EU sanctions list integration
  - [ ] UN sanctions list integration
  - [ ] PEP database integration
  - [ ] Adverse media screening

- [ ] **Case Management**
  - [ ] Create compliance case for manual reviews
  - [ ] Assign cases to compliance officers
  - [ ] Track case resolution time
  - [ ] Generate SAR filing data
  - [ ] Audit trail for all decisions

---

## 🟡 Phase 2: Security & Stability (Weeks 5-6)

### 2.1 Database Migrations ✅ COMPLETE
**Current State:** Clean, documented migration strategy  
**Effort:** 1 week | **Status:** ✅ COMPLETE

- [x] Setup Flyway migration framework
- [x] Create baseline migration (`V1__baseline_schema.sql`)
  - [x] Entity-aligned schema (VARCHAR for enums, TEXT for JSON)
  - [x] Seed test participant + API key
- [x] Create migration for existing DB fixes (`V2__fix_existing_schema.sql`)
  - [x] Handle enum type to VARCHAR conversion
  - [x] Fix foreign key constraints with CASCADE DELETE
  - [x] Add missing columns for FX quotes
- [x] Configure `ddl-auto: validate` for Orchestrator (production-safe)
- [x] **Streamlined Docker init scripts:**
  - [x] `01-extensions.sql` - Only creates extensions + enum types
  - [x] `02-fake-banks-schema.sql` - Fake bank schema + seed data (dev only)
  - [x] Removed redundant schema creation (Flyway is source of truth)
- [x] **Service-specific seeding:**
  - [x] Treasury `data.sql` seeds liquidity pools (USD, CAD, EUR)
  - [x] Conditional seeding via `spring.sql.init.mode` (disabled in prod)
- [x] **Documentation:** `docs/DATABASE_MIGRATIONS.md`
- [ ] Setup rollback procedures (future)
- [ ] Add migration to CI/CD pipeline (future)

### 2.2 Error Handling & Resilience
**Current State:** Basic error handling only  
**Effort:** 1 week

- [ ] **Circuit Breakers**
  - [ ] Add Resilience4j to all service clients
  - [ ] Configure failure thresholds (5 failures = open)
  - [ ] Add half-open state for recovery testing
  - [ ] Implement fallback responses

- [ ] **Retry Logic**
  - [ ] Implement exponential backoff with jitter
  - [ ] Configure max retries per operation type
  - [ ] Add retry budget (max 20% of requests)
  - [ ] Log retry attempts for debugging

- [ ] **Dead Letter Queues**
  - [ ] Create DLQ topics in Kafka
  - [ ] Route failed messages to DLQ
  - [ ] Build DLQ monitoring dashboard
  - [ ] Create DLQ replay mechanism

### 2.3 Monitoring & Alerting
**Current State:** Grafana exists but no alerts configured  
**Effort:** 1 week

- [ ] **Key Metrics**
  - [ ] Transfer success rate (target: 99.9%)
  - [ ] API latency P95 (target: <400ms)
  - [ ] Error rate by service
  - [ ] Kafka consumer lag
  - [ ] Database connection pool usage

- [ ] **Alert Rules**
  - [ ] Error rate > 1% for 5 minutes → Page
  - [ ] P95 latency > 2s for 5 minutes → Page
  - [ ] Kafka lag > 1000 messages → Warn
  - [ ] Database connections > 80% → Warn
  - [ ] Transfer failures > 10/hour → Page

- [ ] **Dashboards**
  - [ ] Transfer flow dashboard
  - [ ] Service health dashboard
  - [ ] Business metrics dashboard
  - [ ] Compliance dashboard

### 2.4 Logging & Audit Trail
**Current State:** Basic logging only  
**Effort:** 1 week

- [ ] **Structured Logging**
  - [ ] Add correlation IDs to all logs
  - [ ] Include transfer_id in relevant logs
  - [ ] Add participant_id context
  - [ ] Mask PII in logs (account numbers, names)

- [ ] **Audit Events**
  - [ ] Log all transfer state changes
  - [ ] Log all API key usage
  - [ ] Log compliance decisions
  - [ ] Log manual overrides
  - [ ] Immutable audit log storage

---

## 🟡 Phase 3: Bank Connectors (Weeks 7-10)

> **Goal:** Replace fake banks with real bank integrations

### 3.1 Bank Connector Abstraction
**Effort:** 1 week

- [ ] Create `BankConnector` interface
  - [ ] `debit(account, amount, reference): Result<TransactionId>`
  - [ ] `credit(account, amount, reference): Result<TransactionId>`
  - [ ] `getStatus(transactionId): TransactionStatus`
  - [ ] `getBalance(account): Balance`

- [ ] Implement `FakeBankConnector` (current fake banks)
- [ ] Add connector factory for environment-based selection
- [ ] Create connector health checks

### 3.2 US Bank Connector (ACH)
**Effort:** 2-3 weeks

- [ ] **Chase/Wells Fargo ACH Integration**
  - [ ] Implement NACHA file format generation
  - [ ] Setup SFTP client for file upload
  - [ ] Parse return files (R01-R10 codes)
  - [ ] Handle NOC (Notification of Change)
  - [ ] Implement reconciliation logic

- [ ] **Same-Day ACH Support**
  - [ ] Implement submission windows
  - [ ] Handle cutoff times
  - [ ] Track settlement timing

- [ ] **Return Handling**
  - [ ] R01 (Insufficient Funds) → Retry or fail
  - [ ] R02 (Account Closed) → Fail + notify
  - [ ] R03 (No Account) → Fail + notify
  - [ ] R10 (Not Authorized) → Fail + compliance review

### 3.3 Canadian Bank Connector (EFT)
**Effort:** 2-3 weeks

- [ ] **TD/RBC EFT Integration**
  - [ ] Implement CPA file format
  - [ ] Setup secure file transfer
  - [ ] Parse return files
  - [ ] Handle daily batch processing

- [ ] **Interac e-Transfer (Optional)**
  - [ ] API integration
  - [ ] Auto-deposit handling
  - [ ] Notification processing

### 3.4 Settlement Tracking
**Effort:** 1 week

- [ ] Create `settlements` table
- [ ] Track bank transaction IDs
- [ ] Monitor settlement timing
- [ ] Reconciliation reporting
- [ ] Handle settlement failures

---

## 🟢 Phase 4: Developer Experience (Weeks 11-12)

### 4.1 OpenAPI Documentation
**Effort:** 1 week

- [ ] Add SpringDoc OpenAPI to all services
- [ ] Generate OpenAPI 3.0 spec
- [ ] Setup Swagger UI at `/docs`
- [ ] Add request/response examples
- [ ] Document error codes
- [ ] Add authentication documentation

### 4.2 TypeScript SDK
**Effort:** 2 weeks

- [ ] Generate SDK from OpenAPI spec
- [ ] Add authentication helpers
- [ ] Implement webhook signature verification
- [ ] Add retry logic
- [ ] Add TypeScript definitions
- [ ] Publish to NPM (`@apex-payments/sdk`)
- [ ] Create usage examples

### 4.3 Sandbox Environment
**Effort:** 1 week

- [ ] Create sandbox mode flag
- [ ] Route sandbox requests to fake banks
- [ ] Provide test API keys
- [ ] Create test account explorer
- [ ] Add sandbox-specific documentation

---

## 🟢 Phase 5: Testing & QA (Weeks 13-14)

### 5.1 Unit Testing
**Target:** 80% code coverage

- [ ] Orchestrator service tests
- [ ] Ledger service tests
- [ ] Treasury service tests
- [ ] FX service tests
- [ ] Compliance service tests
- [ ] Mock all external dependencies

### 5.2 Integration Testing
- [ ] Test service-to-service communication
- [ ] Test database transactions
- [ ] Test Kafka message flows
- [ ] Test Redis caching
- [ ] Test circuit breakers

### 5.3 End-to-End Testing
- [ ] Complete USD→CAD transfer flow
- [ ] Complete CAD→USD transfer flow
- [ ] Failure and compensation flows
- [ ] Compliance rejection flows
- [ ] Webhook delivery verification

### 5.4 Performance Testing
- [ ] Load testing (target: 1000 TPS)
- [ ] Stress testing (find breaking point)
- [ ] Soak testing (24 hours)
- [ ] API latency benchmarks

---

## 🟢 Phase 6: Production Hardening (Weeks 15-16)

### 6.1 Kong Gateway Configuration
- [ ] Configure routes for all services
- [ ] Setup rate limiting plugins
- [ ] Add JWT validation plugin
- [ ] Configure request size limits
- [ ] Add CORS headers
- [ ] Setup request logging

### 6.2 Security Hardening
- [ ] Enable mTLS between services
- [ ] Configure network policies
- [ ] Setup AWS KMS for secrets
- [ ] Enable field-level encryption for PII
- [ ] Security audit

### 6.3 Kubernetes Deployment
- [ ] Create Kubernetes manifests
- [ ] Setup Helm charts
- [ ] Configure horizontal pod autoscaling
- [ ] Setup pod disruption budgets
- [ ] Configure resource limits

### 6.4 Disaster Recovery
- [ ] Setup database replication
- [ ] Create backup procedures
- [ ] Test restore procedures
- [ ] Document RTO/RPO
- [ ] Create runbooks

---

## 📜 Regulatory Track (Parallel - 3-6 months)

> **Note:** Start these immediately - they take time and are blocking for production

### Licensing
- [ ] **US FinCEN MSB Registration** (30 days)
  - [ ] Prepare registration documents
  - [ ] Submit registration
  - [ ] Implement BSA compliance program

- [ ] **State Money Transmitter Licenses** (3-6 months)
  - [ ] Prioritize: CA, NY, TX, FL (highest volume states)
  - [ ] Prepare applications
  - [ ] Obtain surety bonds
  - [ ] Submit applications

- [ ] **Canada FINTRAC MSB** (30-60 days)
  - [ ] Register as MSB
  - [ ] Implement compliance program
  - [ ] Appoint compliance officer

### Compliance Programs
- [ ] Create AML/BSA compliance manual
- [ ] Document KYC/KYB procedures
- [ ] Create SAR filing procedures
- [ ] Implement transaction monitoring
- [ ] Create employee training program

### Bank Partnerships
- [ ] **US Partner Bank**
  - [ ] Identify potential partners (Cross River, Evolve)
  - [ ] Complete due diligence
  - [ ] Sign processing agreement

- [ ] **Canada Partner Bank**
  - [ ] Identify potential partners (DC Bank, Peoples Trust)
  - [ ] Complete due diligence
  - [ ] Sign processing agreement

### Audits
- [ ] SOC2 Type 1 preparation
- [ ] Penetration testing
- [ ] Code security review

---

## 🎯 Success Metrics

### Technical KPIs
| Metric | Target | Current |
|--------|--------|---------|
| API Uptime | 99.95% | N/A (dev) |
| P95 Latency | <400ms | ~200ms |
| Transfer Success Rate | 99.9% | 100% (fake banks) |
| Test Coverage | 80% | ~10% |
| Security Incidents | 0 | 0 |

### Business KPIs
| Metric | Target | Current |
|--------|--------|---------|
| Pilot Customers | 5 | 0 |
| Monthly Volume | $1M | $0 |
| Transfer Time | <10 seconds | ~2 seconds |
| Error Rate | <0.1% | 0% (fake banks) |

---

## 📅 Timeline Summary

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                         V1 PRODUCTION TIMELINE                               │
├─────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│  PHASE 0   ████████████████████████████████ COMPLETE                        │
│  Local Dev Environment                                                       │
│                                                                              │
│  PHASE 1   ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░ Weeks 1-4                       │
│  Webhooks, Auth, FX, Compliance                                              │
│                                                                              │
│  PHASE 2   ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░ Weeks 5-6                       │
│  Security & Stability                                                        │
│                                                                              │
│  PHASE 3   ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░ Weeks 7-10                      │
│  Bank Connectors (ACH/EFT)                                                   │
│                                                                              │
│  PHASE 4   ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░ Weeks 11-12                     │
│  Developer Experience                                                        │
│                                                                              │
│  PHASE 5   ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░ Weeks 13-14                     │
│  Testing & QA                                                                │
│                                                                              │
│  PHASE 6   ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░ Weeks 15-16                     │
│  Production Hardening                                                        │
│                                                                              │
│  ─────────────────────────────────────────────────────────────────────────  │
│  REGULATORY ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░ Parallel (3-6mo) │
│                                                                              │
└─────────────────────────────────────────────────────────────────────────────┘

Total: 16 weeks (4 months) to V1 MVP
Regulatory: 3-6 months (run in parallel)
```

---

## 🚀 Immediate Next Steps

### This Week
1. **Start Webhook Delivery System** - Most critical missing piece
2. **Start FinCEN MSB paperwork** - Long lead time
3. **Design bank connector abstraction** - Foundation for real banks

### Next 2 Weeks
1. Complete webhook delivery with retries
2. Implement proper API key management
3. Create OpenAPI spec from existing endpoints

### Next Month
1. Integrate real FX provider (Wise Business API)
2. Integrate real compliance screening (ComplyAdvantage)
3. Begin ACH connector development

---

## 📝 Notes

1. **Phase 0 is complete** - We have a solid local development environment
2. **Phase 1 is the critical path** - Everything else depends on these integrations
3. **Regulatory is the long pole** - Start immediately, don't wait for code
4. **Bank connectors take time** - Budget 4-6 weeks, not 2
5. **Test coverage is debt** - Pay it down in Phase 5, not later
6. **Security is not optional** - Include in every phase, not just Phase 6

---

## 🔗 Related Documents

- [README.md](./README.md) - Project overview and architecture
- [docs/PRD.md](./docs/PRD.md) - Product requirements
- [docs/API.md](./docs/API.md) - API reference
- [docs/TDD.md](./docs/TDD.md) - Technical design

---

*This document is the single source of truth for APEX development status. Update it as tasks are completed.*
