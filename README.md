# APEX Payment Rail

<div align="center">

![APEX Logo](https://img.shields.io/badge/APEX-Payment%20Rail-blue?style=for-the-badge)
[![License](https://img.shields.io/badge/License-MIT-green.svg?style=for-the-badge)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-1.9.10-purple.svg?style=for-the-badge)](https://kotlinlang.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.1.5-brightgreen.svg?style=for-the-badge)](https://spring.io/projects/spring-boot)

**Instant, low-cost cross-border payments for USD ↔ CAD transfers**

[Getting Started](#-quick-start) • [Architecture](#-architecture) • [API Reference](#-api-reference) • [Development](#-development)

</div>

---

## 📖 Overview

APEX is a modern payment rail designed to facilitate instant cross-border USD/CAD transfers. Built with a microservices architecture, it provides:

- **⚡ Instant Transfers** - Real-time cross-border payments between US and Canadian banks
- **💱 Competitive FX** - Market-rate currency conversion with transparent spreads
- **🔒 Full Compliance** - Built-in KYC, AML, and sanctions screening
- **📊 Real-time Tracking** - Complete visibility into transfer status and history
- **🛡️ Saga Pattern** - Reliable distributed transactions with automatic compensation
## 🎯 What is APEX?

**APEX is a Payment Rail / Infrastructure Provider** (like Wise, CurrencyCloud, or Plaid) — NOT a consumer-facing service.

```
┌─────────────────────────────────────────────────────────────────────────┐
│                         PAYMENTS ECOSYSTEM                               │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                          │
│   END USERS          PLATFORMS              RAILS              BANKS    │
│   (Consumers)        (Your Customers)       (APEX)             (Partners)│
│                                                                          │
│   👤 Alice      →    🏢 Fintech App    →    🛤️ APEX      →    🏦 Chase   │
│   (sends $)          (uses APEX API)        (orchestrates)     (settles) │
│                                                                          │
│   👤 Bob        →    🏢 Payroll SaaS   →    🛤️ APEX      →    🏦 TD Bank │
│   (receives $)       (uses APEX API)        (FX, compliance)   (settles) │
│                                                                          │
└─────────────────────────────────────────────────────────────────────────┘
```

### APEX's Role

| We ARE | We are NOT |
|--------|------------|
| B2B infrastructure | Consumer app |
| API-first platform | Bank |
| Payment orchestrator | Money transmitter (we partner with licensed entities) |
| FX aggregator | Payment processor like Stripe |
| Compliance layer | End-user interface |

### Target Customers

| Customer Type | Use Case | Example |
|---------------|----------|---------|
| **Fintechs** | Cross-border payments in their app | Remittance startups |
| **Payroll Platforms** | Pay contractors in CAD | Remote.com, Deel |
| **E-commerce** | Pay CAD suppliers | Shopify merchants |
| **Marketplaces** | Cross-border payouts | Freelance platforms |
| **Banks** | White-label FX corridor | Regional banks |

## 🌍 Real-World Example: Alice Pays Bob

Let's walk through a **concrete example** of how APEX works in practice:

### The Scenario

> **Alice** (in New York) needs to pay **Bob** (in Toronto) $1,000 USD for freelance design work.  
> Alice uses **RemitNow**, a fintech app that has integrated APEX's API.

```
┌──────────────────────────────────────────────────────────────────────────────┐
│                    🎬 THE COMPLETE STORY                                      │
└──────────────────────────────────────────────────────────────────────────────┘

👤 ALICE (New York)                    👤 BOB (Toronto)
   │                                      │
   │  "I need to pay Bob $1000           │  "I completed the design
   │   for his design work"              │   work, waiting for payment"
   │                                      │
   ▼                                      │
┌──────────────────┐                      │
│  📱 RemitNow App │ ◄── Alice opens the app, enters:
│  (Fintech)       │     • Bob's Canadian bank details
│                  │     • Amount: $1,000 USD
│  "Send $1000 to  │     • Purpose: "Freelance payment"
│   Bob in Canada" │
└────────┬─────────┘
         │
         │ RemitNow calls APEX API
         │ (Alice never sees APEX)
         ▼
┌──────────────────────────────────────────────────────────────────────────┐
│                           🛤️ APEX PAYMENT RAIL                           │
│                                                                          │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐    │
│  │ Compliance  │  │     FX      │  │  Treasury   │  │   Ledger    │    │
│  │   Check     │→ │   Quote     │→ │  Reserve    │→ │   Entry     │    │
│  │             │  │             │  │             │  │             │    │
│  │ ✓ KYC Pass  │  │ Rate: 1.35  │  │ Reserved    │  │ Debit USD   │    │
│  │ ✓ No OFAC   │  │ Fee: $2.50  │  │ CAD $1,350  │  │ Credit CAD  │    │
│  │ ✓ AML Clear │  │ Lock: 30s   │  │             │  │             │    │
│  └─────────────┘  └─────────────┘  └─────────────┘  └─────────────┘    │
│                                                                          │
│  Settlement via partner banks:                                           │
│  • Wells Fargo (US) ──ACH──► APEX receives Alice's $1,000               │
│  • RBC (Canada) ──EFT──► Bob receives CAD $1,350                        │
│                                                                          │
└──────────────────────────────────────────────────────────────────────────┘
         │
         │ APEX sends webhook to RemitNow
         ▼
┌──────────────────┐                      ┌──────────────────┐
│  📱 RemitNow App │                      │  🏦 Bob's Bank   │
│                  │                      │  (TD Bank)       │
│  "Transfer       │                      │                  │
│   Complete! ✅"   │                      │  +CAD $1,350.00  │
│                  │                      │  "From: Alice    │
│  Alice sees:     │                      │   via RemitNow"  │
│  • Sent: $1,000  │                      │                  │
│  • Bob gets:     │                      │  Bob sees the    │
│    CAD $1,350    │                      │  deposit! 🎉     │
│  • Fee: $2.50    │                      │                  │
└──────────────────┘                      └──────────────────┘
```

### What Each Party Sees

| Party | Experience | Sees APEX? |
|-------|------------|------------|
| **Alice** (sender) | "I used RemitNow to send money to Bob" | ❌ No |
| **Bob** (recipient) | "I got paid via RemitNow" | ❌ No |
| **RemitNow** (fintech) | "We used APEX API for the transfer" | ✅ Yes |
| **Banks** | "We processed ACH/EFT transactions" | ❌ No (just see APEX as a client) |

### The Key Insight

> **APEX is invisible to end users.** We're the infrastructure layer that makes RemitNow's "Send money to Canada" button actually work. RemitNow focuses on their app/UX, and we handle the complex payment orchestration behind the scenes.

This is exactly like how **Stripe** powers payments for millions of websites (users never see Stripe), or how **Twilio** powers SMS (users just see messages from apps).

## 💰 Real-World Transaction Flow

Here's how a real USD→CAD transfer works through APEX:

```
┌──────────────────────────────────────────────────────────────────────────────┐
│                    REAL TRANSACTION FLOW: $1000 USD → CAD                    │
└──────────────────────────────────────────────────────────────────────────────┘

1️⃣ CUSTOMER INITIATES (Fintech App)
   ┌─────────────────────────────────────────────────────────────┐
   │  Fintech App (e.g., RemitNow) calls APEX API:               │
   │                                                              │
   │  POST /api/v1/transfers                                      │
   │  {                                                           │
   │    "source": { "account": "US-CHECKING-123", "amount": 1000 }│
   │    "destination": { "account": "CA-CHECKING-456" }           │
   │    "purpose": "payroll"                                      │
   │  }                                                           │
   └─────────────────────────────────────────────────────────────┘
                                │
                                ▼
2️⃣ APEX ORCHESTRATOR (Our Brain)
   ┌─────────────────────────────────────────────────────────────┐
   │  Saga Orchestration:                                         │
   │                                                              │
   │  Step 1: Compliance Check                                    │
   │          • KYC/KYB verification                              │
   │          • Sanctions screening (OFAC, EU lists)              │
   │          • Transaction limits & AML pattern detection        │
   │                                                              │
   │  Step 2: FX Quote                                            │
   │          • Get rates from providers (Wise, CurrencyCloud)    │
   │          • Lock rate for 30 seconds                          │
   │          • Apply spread (our revenue)                        │
   │          • $1000 USD = $1347.50 CAD (rate: 1.3475)          │
   │                                                              │
   │  Step 3: Treasury Reserve                                    │
   │          • Reserve CAD from our liquidity pool               │
   │          • Ensure we have funds to pay out                   │
   │                                                              │
   │  Step 4: Ledger Entry                                        │
   │          • Double-entry accounting                           │
   │          • Debit: Customer USD account                       │
   │          • Credit: APEX USD pool                             │
   │          • Debit: APEX CAD pool                              │
   │          • Credit: Destination CAD account                   │
   └─────────────────────────────────────────────────────────────┘
                                │
                                ▼
3️⃣ SETTLEMENT (Real Bank Rails)
   ┌─────────────────────────────────────────────────────────────┐
   │  US LEG (Debit $1000 USD):                                  │
   │  ┌─────────────┐    ACH/FedNow    ┌─────────────┐          │
   │  │ Customer's  │ ───────────────► │ APEX's US   │          │
   │  │ US Bank     │                  │ Partner Bank│          │
   │  │ (Chase)     │                  │ (Wells Fargo)│         │
   │  └─────────────┘                  └─────────────┘          │
   │                                                              │
   │  CA LEG (Credit $1347.50 CAD):                              │
   │  ┌─────────────┐    EFT/Interac   ┌─────────────┐          │
   │  │ APEX's CA   │ ───────────────► │ Recipient's │          │
   │  │ Partner Bank│                  │ CA Bank     │          │
   │  │ (RBC)       │                  │ (TD Bank)   │          │
   │  └─────────────┘                  └─────────────┘          │
   └─────────────────────────────────────────────────────────────┘
                                │
                                ▼
4️⃣ COMPLETION & WEBHOOK
   ┌─────────────────────────────────────────────────────────────┐
   │  POST webhook to Fintech App:                                │
   │  {                                                           │
   │    "transfer_id": "txn_abc123",                              │
   │    "status": "completed",                                    │
   │    "source_amount": 1000.00,                                 │
   │    "destination_amount": 1347.50,                            │
   │    "fx_rate": 1.3475,                                        │
   │    "fee": 2.50,                                              │
   │    "completed_at": "2025-12-25T15:30:00Z"                   │
   │  }                                                           │
   └─────────────────────────────────────────────────────────────┘
```

### Banking & Provider Network (Production)

```
┌─────────────────────────────────────────────────────────────────┐
│                    APEX PARTNER NETWORK                          │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  🇺🇸 US PARTNER BANKS              🇨🇦 CA PARTNER BANKS         │
│  ├── Wells Fargo (ACH)            ├── RBC (EFT origination)    │
│  ├── JPMorgan (FedNow, Wire)      ├── TD Bank (Interac)        │
│  └── Cross River (BaaS)           └── DC Bank (cross-border)   │
│                                                                  │
│  💱 FX PROVIDERS                   ✅ COMPLIANCE PROVIDERS       │
│  ├── Wise (retail rates)          ├── Dow Jones (sanctions)    │
│  ├── CurrencyCloud (wholesale)    ├── Refinitiv (AML)          │
│  └── XE (backup/comparison)       └── Plaid (account verify)   │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

### Revenue Model

```
┌─────────────────────────────────────────────────────────────────┐
│                    APEX REVENUE STREAMS                          │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  1. FX SPREAD (Primary Revenue)                                 │
│     • Mid-market rate: 1.3500                                   │
│     • Our rate to customer: 1.3475 (25 bps spread)              │
│     • On $1M daily volume = ~$250/day = $91K/year               │
│                                                                  │
│  2. TRANSACTION FEES                                             │
│     • Per-transfer fee: $0.50 - $2.50                           │
│     • Volume tiers for large customers                          │
│                                                                  │
│  3. API ACCESS                                                   │
│     • Monthly platform fee: $500-5000/month                     │
│     • Based on API calls and features                           │
│                                                                  │
│  4. FLOAT INCOME                                                 │
│     • Interest on pre-funded accounts                           │
│     • Treasury management of liquidity pools                    │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

| Revenue Stream | Description | Example |
|----------------|-------------|---------|
| **FX Spread** | Markup on mid-market rate (10-50 bps) | $2.50 on $1000 transfer |
| **Transaction Fee** | Per-transfer fee | $0.50 - $2.50 per transfer |
| **Platform Fee** | Monthly API access | $500 - $5000/month |
| **Float Income** | Interest on pre-funded accounts | Treasury yield |

### Current State vs Production

| Component | Current (Dev) | Production |
|-----------|---------------|------------|
| **Banks** | Fake Bank simulators | Real bank APIs (Plaid, MX) |
| **FX** | Hardcoded 1.35 rate | Wise/CurrencyCloud APIs |
| **Compliance** | Mock screening | Dow Jones, Refinitiv |
| **Settlement** | Instant (simulated) | ACH (1-3 days), FedNow (instant) |
| **Licensing** | None | FinCEN MSB, State MTLs, FINTRAC |

## 📐 Architecture Summary

```
┌─────────────────────────────────────────────────────────────────────────┐
│                                                                          │
│                         APEX PAYMENT RAIL                                │
│                                                                          │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │                     EXTERNAL (API Layer)                          │  │
│  │   • REST API for partners                                         │  │
│  │   • Webhooks for async updates                                    │  │
│  │   • SDKs (TypeScript, Python, Go)                                │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                    │                                     │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │                     ORCHESTRATION LAYER                           │  │
│  │   • Saga pattern for distributed transactions                     │  │
│  │   • Idempotency for exactly-once processing                      │  │
│  │   • Retry logic with exponential backoff                         │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                    │                                     │
│  ┌────────┐ ┌────────┐ ┌────────┐ ┌────────┐ ┌────────┐               │
│  │ Ledger │ │Treasury│ │   FX   │ │Complnc │ │Settlmt │               │
│  │Service │ │Service │ │Service │ │Service │ │Service │               │
│  └────────┘ └────────┘ └────────┘ └────────┘ └────────┘               │
│       │          │          │          │          │                     │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │                     EXTERNAL INTEGRATIONS                         │  │
│  │   • Bank APIs (ACH, FedNow, EFT, Interac)                        │  │
│  │   • FX Providers (Wise, CurrencyCloud)                           │  │
│  │   • Compliance (OFAC, sanctions lists)                           │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                                                          │
└─────────────────────────────────────────────────────────────────────────┘
```

## 🏗️ Architecture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                              API Gateway (Kong)                              │
│                         Rate Limiting • Auth • Routing                       │
└─────────────────────────────────────────────────────────────────────────────┘
                                       │
                                       ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                         Payment Orchestrator (8090)                          │
│           Saga Coordinator • Transfer Lifecycle • Event Publishing          │
└─────────────────────────────────────────────────────────────────────────────┘
            │              │              │              │
            ▼              ▼              ▼              ▼
    ┌──────────────┐ ┌──────────────┐ ┌──────────────┐ ┌──────────────┐
    │   Ledger     │ │   Treasury   │ │      FX      │ │  Compliance  │
    │   (8091)     │ │   (8092)     │ │   (8093)     │ │    (8094)    │
    │              │ │              │ │              │ │              │
    │ • Accounts   │ │ • Liquidity  │ │ • Quotes     │ │ • KYC/KYB    │
    │ • Balances   │ │ • Pools      │ │ • Rates      │ │ • Sanctions  │
    │ • Entries    │ │ • Reserves   │ │ • Lock       │ │ • AML        │
    └──────────────┘ └──────────────┘ └──────────────┘ └──────────────┘
            │                                                │
            ▼                                                ▼
    ┌──────────────────────────────────────────────────────────────────┐
    │                      Bank Connectors Layer                        │
    │           US Banks (ACH/FedNow) ◄──────► CA Banks (EFT/Interac)  │
    └──────────────────────────────────────────────────────────────────┘
            │                                                │
            ▼                                                ▼
    ┌──────────────┐                                ┌──────────────┐
    │ Fake Bank US │                                │ Fake Bank CA │
    │   (8181)     │                                │    (8182)    │
    │ Chase Sim    │                                │  TD Sim      │
    └──────────────┘                                └──────────────┘
```

### Core Services

| Service | Port | Description |
|---------|------|-------------|
| **Payment Orchestrator** | 8090 | Main coordination service using saga pattern |
| **Ledger Service** | 8091 | Double-entry accounting, balances, audit trail |
| **Treasury Service** | 8092 | Liquidity pool management, reservations |
| **FX Service** | 8093 | Currency quotes, rate locking, spread calculation |
| **Compliance Service** | 8094 | KYC/KYB, sanctions screening, transaction monitoring |
| **Fake Bank US** | 8181 | US bank simulator (Chase) for testing |
| **Fake Bank CA** | 8182 | Canadian bank simulator (TD) for testing |

### Infrastructure

| Component | Port | Purpose |
|-----------|------|---------|
| PostgreSQL | 5432 | Primary database |
| Redis | 6379 | Caching, sessions, idempotency |
| Kafka | 9092 | Event streaming |
| Kong | 8000/8001 | API Gateway |
| Prometheus | 9090 | Metrics collection |
| Grafana | 3000 | Dashboards |
| Jaeger | 16686 | Distributed tracing |

## 🚀 Quick Start

### Prerequisites

- Docker & Docker Compose
- Node.js 18+ (for CLI)
- (Optional) Task runner: `brew install go-task`

### 1. Start Infrastructure & Services

```bash
# Clone the repository
git clone <repo-url>
cd apex

# Start all services
docker compose up -d

# Or start only what you need for testing
docker compose up -d postgres redis fake-bank-us fake-bank-ca
```

### 2. Install the CLI

```bash
cd apps/cli
npm install
npm run build
npm link
```

Now `apex` command is available globally.

### 3. Run Your First Transfer

```bash
# Interactive transfer - choose accounts, enter amount
apex transfer

# Automated test transfer
apex test transfer

# Or with custom amount
apex test transfer -a 500 -v
```

### 4. Check Service Health

```bash
# Check all services
apex health

# Check individual service
curl http://localhost:8181/api/v1/health
```

## 💻 Development

### Project Structure

```
apex/
├── apps/                           # Microservices
│   ├── orchestrator/               # Payment orchestrator (Kotlin)
│   ├── ledger/                     # Ledger service (Kotlin)
│   ├── treasury/                   # Treasury service (Kotlin)
│   ├── fx/                         # FX service (Kotlin)
│   ├── compliance/                 # Compliance service (Kotlin)
│   ├── fake-banks/                 # Bank simulators (Kotlin)
│   └── cli/                        # Command-line tool (TypeScript)
│
├── infra/                          # Infrastructure configs
│   ├── postgres/                   # Database schema & seeds
│   ├── monitoring/                 # Prometheus, Grafana configs
│   ├── kafka/                      # Kafka topic configs
│   └── localstack/                 # AWS local mocks
│
├── docs/                           # Documentation
│   ├── API.md                      # API reference
│   └── PRD.md                      # Product requirements
│
├── docker-compose.yml              # Service orchestration
├── Taskfile.yml                    # Development tasks
└── README.md
```

### Tech Stack

| Layer | Technology |
|-------|------------|
| **Language** | Kotlin 1.9 |
| **Framework** | Spring Boot 3.1 |
| **Database** | PostgreSQL 15 |
| **Cache** | Redis 7 |
| **Messaging** | Apache Kafka |
| **API Gateway** | Kong 3.4 |
| **Monitoring** | Prometheus + Grafana |
| **Tracing** | Jaeger |
| **CLI** | TypeScript + Commander.js |

### Development Commands

```bash
# Using Task runner
task up              # Start all services
task down            # Stop all services
task logs            # View logs
task db:reset        # Reset database
task test            # Run all tests
task test:transfer   # Run transfer test

# Using Docker directly
docker compose up -d
docker compose logs -f
docker compose down -v
```

## 🖥️ CLI Reference

The APEX CLI provides commands for managing the payment rail system.

### Installation

```bash
cd apps/cli
npm install
npm run build
npm link          # Makes 'apex' command available globally
```

### Commands Overview

| Command | Description |
|---------|-------------|
| `apex setup` | Setup development environment (checks prerequisites, starts services) |
| `apex health` | Check health status of all services |
| `apex transfer` | **Interactive cross-border transfer** (select accounts, enter amount) |
| `apex transfer quick` | Quick transfer with CLI parameters |
| `apex services <cmd>` | Manage services (up, down, restart, logs, list, build) |
| `apex db <cmd>` | Database operations (connect, migrate, seed, reset, backup) |
| `apex test <cmd>` | Run tests (transfer, health) |
| `apex help` | Interactive help system |

### Service Management

```bash
# Start/Stop services
apex services up              # Start all services
apex services up --build      # Build and start services
apex services down            # Stop all services
apex services restart         # Restart all services
apex services restart ledger  # Restart specific service

# View service information
apex services list            # List all services with ports
apex services logs            # View logs for all services
apex services logs -f         # Follow log output
apex services logs ledger     # Logs for specific service

# Build services
apex services build           # Build all services
apex services build --no-cache # Build without cache
```

### Database Operations

```bash
# Connect to database
apex db connect                        # Connect to default database
apex db connect -d apex_ledger         # Connect to specific database

# Database management
apex db info                           # Show database information
apex db migrate                        # Run all migrations
apex db seed                           # Seed with test data
apex db reset                          # Reset database (with confirmation)
apex db reset -f                       # Reset without confirmation

# Backup and restore
apex db backup                         # Backup all databases
apex db backup -d apex_orchestrator    # Backup specific database
apex db restore backup.sql             # Restore from backup

# Execute SQL
apex db exec "SELECT * FROM transfers LIMIT 5"
apex db exec "SELECT * FROM accounts" -d apex_ledger
```

### Health Checks

```bash
apex health            # Check all services
apex health -v         # Verbose output
```

### Interactive Transfer 💸

The CLI includes an interactive transfer feature for testing cross-border payments:

```bash
apex transfer
```

This launches an interactive wizard that:
1. **Fetches all accounts** from US and CA banks
2. **Displays accounts** with balances, bank names, and account holders
3. **Lets you select** source (debit) and destination (credit) accounts
4. **Prompts for amount** with validation against available balance
5. **Shows transfer summary** including FX conversion preview
6. **Executes the transfer** with real-time progress
7. **Displays updated balances** after completion

**Example Flow:**
```
💸 APEX Interactive Transfer

✔ Found 48 US accounts and 45 CA accounts

? Select SOURCE account (debit from):
❯ 🇺🇸 John Smith (Chase) - USD $93,850.00
  🇺🇸 Jane Doe (Chase) - USD $50,000.00
  🇨🇦 Michael Brown (TD Bank) - CAD $85,000.00
  ...

? Select DESTINATION account (credit to):
  🇺🇸 Jane Doe (Chase) - USD $50,000.00
❯ 🇨🇦 Michael Brown (TD Bank) - CAD $85,000.00
  ...

? Enter amount to transfer (USD): 1000.00

📋 Transfer Summary
From: 🇺🇸 John Smith - Chase - $93,850.00 USD
To:   🇨🇦 Michael Brown - TD Bank - $85,000.00 CAD
Amount: $1,000.00 USD → $1,350.00 CAD (Rate: 1.35)

? Proceed with this transfer? Yes

✔ Debited USD $1000.00 from John Smith
✔ Credited CAD $1350.00 to Michael Brown

✅ Transfer Completed Successfully!
```

**Quick Transfer (Non-Interactive):**
```bash
# Transfer with parameters directly
apex transfer quick \
  --from 1234567890 \
  --to 8765432100 \
  --amount 500 \
  --from-bank us \
  --to-bank ca
```

### Running Tests

```bash
# Transfer test (automated)
apex test transfer               # Run end-to-end transfer test
apex test transfer -a 500        # Test with custom amount ($500)
apex test transfer -v            # Verbose mode
apex test transfer --skip-verification  # Skip account verification

# Health test
apex test health                 # Run health checks as a test
```

### Environment Setup

```bash
apex setup                 # Full setup (checks prerequisites, starts services)
apex setup --skip-checks   # Skip prerequisite checks
```

### Building Services

```bash
# Build a specific service
cd apps/ledger
./gradlew bootJar

# Build all services via Docker
docker compose build

# Rebuild a specific service
docker compose build ledger-service
```

## 📡 API Reference

### Create Transfer

```bash
curl -X POST http://localhost:8090/api/v1/transfers \
  -H "Content-Type: application/json" \
  -H "X-API-Key: your-api-key" \
  -H "Idempotency-Key: unique-key-123" \
  -d '{
    "source_account": {
      "routing_number": "021000021",
      "account_number": "1234567890",
      "country": "US"
    },
    "destination_account": {
      "routing_number": "00012345",
      "account_number": "8765432100",
      "country": "CA"
    },
    "amount": "1000.00",
    "source_currency": "USD",
    "destination_currency": "CAD",
    "reference": "Invoice-12345"
  }'
```

### Get FX Quote

```bash
curl -X POST http://localhost:8093/api/v1/quotes \
  -H "Content-Type: application/json" \
  -d '{
    "source_currency": "USD",
    "destination_currency": "CAD",
    "amount": 1000.00,
    "amount_type": "source"
  }'
```

### Check Balance

```bash
curl -X GET http://localhost:8091/api/v1/accounts/{accountId}/balance?currency=USD
```

### Compliance Check

```bash
curl -X POST http://localhost:8094/api/v1/checks \
  -H "Content-Type: application/json" \
  -d '{
    "transfer_id": "uuid-here",
    "sender_name": "John Doe",
    "sender_country": "US",
    "recipient_name": "Jane Smith",
    "recipient_country": "CA",
    "amount": 1000.00,
    "currency": "USD"
  }'
```

## 🧪 Testing

### Test Accounts

| Bank | Routing | Account | Behavior |
|------|---------|---------|----------|
| 🇺🇸 US | 021000021 | 1234567890 | Normal (100K balance) |
| 🇺🇸 US | 021000021 | 9999990001 | Always NSF |
| 🇺🇸 US | 021000021 | 9999990002 | Slow (10s delay) |
| 🇺🇸 US | 021000021 | 9999990003 | Random returns |
| 🇨🇦 CA | 00012345 | 8765432100 | Normal (130K balance) |
| 🇨🇦 CA | 00012345 | 9999990101 | Always NSF |

### Running Tests

```bash
# Quick transfer test
apex test transfer

# Verbose mode with custom amount
apex test transfer -v -a 500

# Skip account verification (faster)
apex test transfer --skip-verification

# Manual curl test
curl -X POST http://localhost:8181/api/v1/transfers \
  -H "Content-Type: application/json" \
  -d '{
    "transfer_type": "debit",
    "routing_number": "021000021",
    "account_number": "1234567890",
    "amount": 100.00,
    "currency": "USD",
    "reference": "TEST-001"
  }'
```

## 🔐 Security

### API Authentication

All API calls require authentication via API key:

```bash
curl -H "X-API-Key: your-api-key" http://localhost:8000/api/v1/...
```

### Idempotency

POST operations support idempotency via the `Idempotency-Key` header:

```bash
curl -X POST http://localhost:8090/api/v1/transfers \
  -H "Idempotency-Key: unique-request-id" \
  ...
```

## 📊 Monitoring

### Dashboards

| Dashboard | URL | Credentials |
|-----------|-----|-------------|
| Grafana | http://localhost:3000 | admin / apex_admin |
| Jaeger | http://localhost:16686 | - |
| Kafka UI | http://localhost:8085 | - |
| PgAdmin | http://localhost:5050 | admin@apex.com / apex_admin |
| Redis Insight | http://localhost:8089 | - |

### Health Endpoints

All services expose health endpoints:

```bash
# Check individual services
curl http://localhost:8181/api/v1/health     # Fake Bank US
curl http://localhost:8182/api/v1/health     # Fake Bank CA
curl http://localhost:8090/actuator/health   # Orchestrator
curl http://localhost:8091/actuator/health   # Ledger
curl http://localhost:8092/actuator/health   # Treasury
curl http://localhost:8093/actuator/health   # FX
curl http://localhost:8094/actuator/health   # Compliance
```

## 🗺️ Roadmap

- [x] Core microservices (Ledger, Treasury, FX, Compliance)
- [x] Fake bank simulators
- [x] CLI tooling
- [x] Docker Compose orchestration
- [ ] Production bank connectors (ACH, FedNow, EFT, Interac)
- [ ] Kubernetes deployment configs
- [ ] ML-based fraud detection
- [ ] Mobile/Web SDKs
- [ ] Multi-region deployment

## 📝 TL;DR

> **APEX is B2B payment infrastructure** — we're the "plumbing" that fintechs and platforms use to move money cross-border. We're similar to Wise's API business or CurrencyCloud, not a consumer app. The fake banks in the codebase simulate what would be real bank API integrations in production.

**In one sentence:** APEX lets any fintech add USD↔CAD transfers to their app with a single API call.

## 📜 License

MIT License - see [LICENSE](LICENSE) for details.

---

<div align="center">

**Built with ❤️ for the future of cross-border payments**

</div>
