# APEX Payment Rail - Final Technical Design Document
## Production-Ready Infrastructure for Instant Cross-Border Payments

**Document Version:** Final 1.0
**Classification:** Confidential - Engineering Implementation
**Target Audience:** Engineering Teams, Financial Institutions, Strategic Partners
**Implementation Stage:** MVP + Advanced Features Ready

---

## Table of Contents - Part 1

1. [Executive Summary & Strategic Positioning](#1-executive-summary--strategic-positioning)
2. [System Architecture Overview](#2-system-architecture-overview)
3. [Business Model & Revenue Architecture](#3-business-model--revenue-architecture)
4. [Complete Technical Architecture](#4-complete-technical-architecture)
5. [Core Service Implementation](#5-core-service-implementation)
6. [Practical Payment Flows & Sequence Diagrams](#6-practical-payment-flows--sequence-diagrams)
7. [Data Architecture & Models](#7-data-architecture--models)

---

## 1. Executive Summary & Strategic Positioning

### 1.1 What APEX Is

APEX is a **payment rail infrastructure** - the digital equivalent of FedNow, ACH, or Interac - purpose-built for instant cross-border payments between USD and CAD. We are NOT a consumer app or wallet; we are the underlying infrastructure that powers cross-border payments for financial institutions.

**Core Infrastructure Components:**
- **Payment Rails:** Direct connections to ACH, FedNow, EFT, and Interac
- **Liquidity Pools:** Pre-funded capital in both USD and CAD for instant settlement
- **FX Engine:** Real-time currency conversion with transparent pricing
- **Compliance Layer:** Institution-level KYB, AML, and sanctions screening
- **Settlement Network:** Double-entry ledger with cryptographic integrity

### 1.2 Target Customers (Who Will Use APEX)

```mermaid
graph TD
    A[APEX Payment Rail] --> B[Traditional Banks]
    A --> C[Digital Banks/Neobanks]
    A --> D[Fintech Platforms]
    A --> E[Payroll Companies]
    A --> F[E-commerce Marketplaces]

    B --> B1[Chase, TD, RBC]
    C --> C1[Chime, Koho, Tangerine]
    D --> D1[Stripe, Square, PayPal]
    E --> E1[Gusto, Rippling, ADP]
    F --> F1[Shopify, Amazon, Etsy]
```

### 1.3 Value Proposition Matrix

| Customer Type | Pain Point | APEX Solution | Integration Method |
|--------------|------------|---------------|-------------------|
| **Stripe/Payment Processors** | Slow cross-border settlements | <10 second transfers | REST API + Webhooks |
| **Shopify/Marketplaces** | High FX fees for sellers | Transparent 15bps markup | Bulk API + Platform Balances |
| **Payroll Companies** | T+3 international payroll | Instant employee payments | Batch Processing API |
| **Traditional Banks** | Legacy SWIFT rails | Modern ISO 20022 messaging | Certificate-based mTLS |
| **Neobanks** | No direct rail access | Instant rail connectivity | OAuth2 + SDK Integration |

### 1.4 Competitive Advantages for Viral Adoption

1. **Speed**: <10 second cross-border transfers vs 1-5 days traditional
2. **Cost**: $0.25 + 15bps transparent pricing vs 3-5% hidden fees
3. **Reliability**: 99.95% uptime with zero liquidity outages
4. **Integration**: Hours to integrate vs months for traditional rails
5. **Compliance**: Built-in automated screening vs manual processes

---

## 2. System Architecture Overview

### 2.1 High-Level Architecture

```mermaid
graph TB
    subgraph "External Clients"
        EC1[Banks via ISO 20022]
        EC2[Fintechs via REST API]
        EC3[Platforms via SDKs]
    end

    subgraph "APEX Core Infrastructure"
        subgraph "API Layer"
            GW[API Gateway<br/>Kong/Istio]
            AUTH[Auth Service<br/>mTLS/OAuth2]
        end

        subgraph "Core Services"
            PO[Payment Orchestrator<br/>Transfer State Machine]
            LS[Ledger Service<br/>Double-Entry Accounting]
            TS[Treasury Service<br/>Liquidity Management]
            FX[FX Service<br/>Rate Engine]
            CS[Compliance Service<br/>KYB/AML/Sanctions]
        end

        subgraph "Settlement Layer"
            USC[US Bank Connector<br/>ACH/FedNow]
            CAC[CA Bank Connector<br/>EFT/Interac]
        end

        subgraph "Data Layer"
            PG[(PostgreSQL<br/>Transactional)]
            RD[(Redis<br/>Cache/Sessions)]
            KF[Kafka<br/>Events]
        end
    end

    subgraph "External Systems"
        USB[US Banks<br/>Chase/Wells]
        CAB[CA Banks<br/>TD/RBC]
        FXP[FX Providers<br/>Market Data]
        COMP[Compliance<br/>Providers]
    end

    EC1 --> GW
    EC2 --> GW
    EC3 --> GW

    GW --> AUTH
    AUTH --> PO

    PO --> LS
    PO --> TS
    PO --> FX
    PO --> CS

    LS --> PG
    TS --> PG
    FX --> RD
    CS --> PG

    PO --> KF

    USC --> USB
    CAC --> CAB
    FX --> FXP
    CS --> COMP
```

### 2.2 Technology Stack

```yaml
# Backend Services
language: Kotlin 1.9
framework: Spring Boot 3.2
functional: Arrow-kt 1.2 (Either types, functional error handling)
orm: Jetbrains Exposed
build: Gradle with Kotlin DSL

# Databases
primary: PostgreSQL 15 (ACID compliance)
cache: Redis 7 (sub-millisecond performance)
streaming: Apache Kafka (event sourcing)

# Infrastructure
orchestration: Kubernetes 1.28
service_mesh: Istio (mTLS, traffic management)
api_gateway: Kong (rate limiting, auth)
ci_cd: GitHub Actions
monitoring: Prometheus + Grafana + Jaeger

# Security
encryption: AES-256-GCM (field-level)
key_management: AWS KMS / HashiCorp Vault
certificates: Let's Encrypt (API) + Custom CA (Banks)

# Cloud Provider
primary_region: AWS US-East-1
secondary_region: AWS CA-Central-1
cdn: CloudFront
dns: Route 53
```

### 2.3 Service Communication Architecture

```mermaid
sequenceDiagram
    participant Client as Financial Institution
    participant Gateway as API Gateway
    participant Auth as Auth Service
    participant Orchestrator as Payment Orchestrator
    participant Services as [Ledger, Treasury, FX, Compliance]
    participant Connectors as Bank Connectors
    participant Banks as External Banks

    Client->>Gateway: HTTPS Request (mTLS/OAuth2)
    Gateway->>Auth: Validate credentials
    Auth-->>Gateway: JWT/Session token
    Gateway->>Orchestrator: Authorized request

    par Parallel service calls
        Orchestrator->>Services: Check compliance
        Services-->>Orchestrator: Approved
    and
        Orchestrator->>Services: Reserve liquidity
        Services-->>Orchestrator: Reserved
    and
        Orchestrator->>Services: Get FX rate
        Services-->>Orchestrator: Rate locked
    end

    Orchestrator->>Services: Post to ledger
    Services-->>Orchestrator: Entry posted

    Orchestrator->>Connectors: Initiate settlement
    Connectors->>Banks: Bank-specific protocol
    Banks-->>Connectors: Confirmation
    Connectors-->>Orchestrator: Settlement initiated

    Orchestrator-->>Gateway: Response
    Gateway-->>Client: Transfer created
```

---

## 3. Business Model & Revenue Architecture

### 3.1 Revenue Streams

```mermaid
graph LR
    subgraph "Revenue Sources"
        A[Transaction Fees<br/>$0.25 per transfer]
        B[FX Spread<br/>15 bps markup]
        C[Volume Discounts<br/>Enterprise tiers]
        D[Premium Services<br/>Enhanced SLAs]
    end

    subgraph "Pricing Tiers"
        E[Starter<br/><10k/month<br/>$0.25 + 15bps]
        F[Growth<br/>10-50k/month<br/>$0.20 + 12bps]
        G[Scale<br/>50-100k/month<br/>$0.15 + 10bps]
        H[Enterprise<br/>>100k/month<br/>Custom]
    end

    A --> E
    B --> E
    C --> F
    C --> G
    D --> H
```

### 3.2 Unit Economics

```yaml
# Per Transaction Economics (USD to CAD $1000 transfer)
revenue:
  transaction_fee: $0.25
  fx_spread: $1.50  # 15bps on $1000
  total: $1.75

costs:
  bank_fees: $0.08  # ACH + EFT costs
  fx_hedging: $0.05  # 5bps hedging cost
  compliance: $0.03  # Screening costs
  infrastructure: $0.02  # AWS, etc.
  operations: $0.02  # Support, monitoring
  total: $0.20

gross_margin: $1.55 (88.6%)
```

### 3.3 Growth Strategy for Viral Adoption

```mermaid
graph TD
    subgraph "Phase 1: MVP Launch (0-6 months)"
        A1[5 Pilot Customers]
        A2[$50M Volume]
        A3[Prove 10x Speed]
        A4[99.9% Reliability]
    end

    subgraph "Phase 2: Market Expansion (6-18 months)"
        B1[50+ Institutions]
        B2[$2B Annual Volume]
        B3[Launch SDKs]
        B4[Add Enterprise Features]
    end

    subgraph "Phase 3: Network Effects (18+ months)"
        C1[200+ Institutions]
        C2[$10B+ Volume]
        C3[Direct Rail Access]
        C4[International Expansion]
    end

    A1 --> B1
    A2 --> B2
    A3 --> B3
    A4 --> B4

    B1 --> C1
    B2 --> C2
    B3 --> C3
    B4 --> C4
```

---

## 4. Complete Technical Architecture

### 4.1 Microservices Architecture

```yaml
services:
  api_gateway:
    purpose: "Entry point for all API requests"
    technology: "Kong or Spring Cloud Gateway"
    responsibilities:
      - Authentication (mTLS, OAuth2, API keys)
      - Rate limiting (per client, per endpoint)
      - Request routing
      - Response caching
      - Metrics collection

  payment_orchestrator:
    purpose: "Core transfer processing engine"
    technology: "Kotlin + Spring Boot + Arrow"
    responsibilities:
      - Transfer state machine management
      - Service orchestration
      - Saga pattern implementation
      - Idempotency handling
      - Error recovery

  ledger_service:
    purpose: "Double-entry accounting system"
    technology: "Kotlin + Exposed ORM"
    responsibilities:
      - Immutable transaction log
      - Balance calculations
      - Audit trail
      - Reconciliation support
      - Checksum verification

  treasury_service:
    purpose: "Liquidity pool management"
    technology: "Kotlin + Spring Boot"
    responsibilities:
      - Pool balance monitoring
      - Liquidity reservation
      - Rebalancing automation
      - Risk assessment
      - Capital optimization

  fx_service:
    purpose: "Foreign exchange operations"
    technology: "Kotlin + Redis caching"
    responsibilities:
      - Rate aggregation (multiple providers)
      - Quote generation
      - Rate locking
      - Markup calculation
      - P&L tracking

  compliance_service:
    purpose: "Regulatory compliance engine"
    technology: "Kotlin + Spring Boot"
    responsibilities:
      - KYB verification
      - Sanctions screening
      - AML rule engine
      - Transaction monitoring
      - Regulatory reporting

  webhook_service:
    purpose: "Event notification system"
    technology: "Kotlin + Kafka"
    responsibilities:
      - Event publishing
      - Webhook delivery
      - Retry logic
      - Signature generation
      - Delivery tracking

  bank_connectors:
    purpose: "External bank integrations"
    technology: "Kotlin + specific bank SDKs"
    responsibilities:
      - Protocol translation
      - Connection pooling
      - Error handling
      - Return processing
      - Settlement tracking
```

### 4.2 Service Endpoints & APIs

```yaml
# Payment Orchestrator Service
payment_orchestrator:
  base_url: "http://payment-orchestrator:8080"
  endpoints:
    - POST /v1/transfers
      request: CreateTransferRequest
      response: Transfer
      description: "Create new transfer"

    - GET /v1/transfers/{id}
      response: Transfer
      description: "Get transfer status"

    - POST /v1/transfers/{id}/cancel
      response: Transfer
      description: "Cancel pending transfer"

    - POST /v1/quotes
      request: QuoteRequest
      response: Quote
      description: "Create FX quote"

    - GET /v1/quotes/{id}
      response: Quote
      description: "Get quote details"

# Ledger Service
ledger_service:
  base_url: "http://ledger-service:8081"
  internal_only: true
  endpoints:
    - POST /internal/entries
      request: LedgerEntryRequest
      response: LedgerEntry
      description: "Post double-entry"

    - GET /internal/balance/{accountId}
      response: Balance
      description: "Get account balance"

    - POST /internal/reconcile
      request: ReconcileRequest
      response: ReconciliationReport
      description: "Run reconciliation"

# Treasury Service
treasury_service:
  base_url: "http://treasury-service:8082"
  internal_only: true
  endpoints:
    - POST /internal/liquidity/reserve
      request: ReserveRequest
      response: Reservation
      description: "Reserve liquidity"

    - POST /internal/liquidity/release
      request: ReleaseRequest
      response: void
      description: "Release reservation"

    - GET /internal/liquidity/status
      response: LiquidityStatus
      description: "Get pool status"

    - POST /internal/rebalance
      request: RebalanceRequest
      response: RebalanceResult
      description: "Trigger rebalancing"

# FX Service
fx_service:
  base_url: "http://fx-service:8083"
  endpoints:
    - GET /v1/rates/{fromCurrency}/{toCurrency}
      response: ExchangeRate
      description: "Get current rate"

    - POST /internal/quote
      request: QuoteRequest
      response: Quote
      description: "Generate locked quote"

    - GET /internal/providers/status
      response: ProviderStatus[]
      description: "FX provider health"

# Compliance Service
compliance_service:
  base_url: "http://compliance-service:8084"
  internal_only: true
  endpoints:
    - POST /internal/screen/transfer
      request: TransferScreeningRequest
      response: ScreeningResult
      description: "Screen transfer"

    - POST /internal/screen/participant
      request: ParticipantScreeningRequest
      response: ScreeningResult
      description: "Screen institution"

    - POST /internal/monitor/transaction
      request: TransactionMonitoringRequest
      response: MonitoringResult
      description: "AML monitoring"
```

### 4.3 Inter-Service Communication Patterns

```mermaid
graph TD
    subgraph "Synchronous Communication"
        A[REST/HTTP]
        B[gRPC for internal]
        C[Circuit breakers]
        D[Retry with backoff]
    end

    subgraph "Asynchronous Communication"
        E[Kafka events]
        F[Redis pub/sub]
        G[Webhook queues]
        H[Background jobs]
    end

    subgraph "Data Consistency"
        I[Strong: Ledger/Treasury]
        J[Eventual: Webhooks/Reports]
        K[Saga: Multi-service txn]
        L[2PC: Critical operations]
    end
```

---

## 5. Core Service Implementation

### 5.1 Payment Orchestrator Implementation

```kotlin
@Service
@Transactional
class PaymentOrchestratorService(
    private val ledgerService: LedgerService,
    private val treasuryService: TreasuryService,
    private val fxService: FxService,
    private val complianceService: ComplianceService,
    private val bankConnectorService: BankConnectorService,
    private val eventPublisher: EventPublisher
) {

    // Main transfer processing with saga pattern
    fun processTransfer(request: CreateTransferRequest): Either<TransferError, Transfer> {
        return Either.fx {
            // Step 1: Create transfer record with idempotency
            val transfer = !createTransferWithIdempotency(request)

            // Step 2: Run compliance checks in parallel
            !performComplianceChecks(transfer)

            // Step 3: Get and lock FX rate if cross-currency
            val fxQuote = if (transfer.requiresFx()) {
                !fxService.createAndLockQuote(transfer)
            } else null

            // Step 4: Reserve liquidity in destination currency
            val reservation = !treasuryService.reserveLiquidity(
                currency = transfer.destinationCurrency,
                amountCents = transfer.destinationAmountCents,
                transferId = transfer.id
            )

            // Step 5: Post to ledger (atomic with balance updates)
            !ledgerService.postTransferEntries(transfer, reservation, fxQuote)

            // Step 6: Update transfer status
            transfer.status = TransferStatus.POSTED
            transfer.postedAt = Instant.now()
            !transferRepository.save(transfer)

            // Step 7: Initiate external settlement asynchronously
            eventPublisher.publish(
                SettlementInitiatedEvent(
                    transferId = transfer.id,
                    urgency = transfer.urgency
                )
            )

            // Step 8: Send webhook notification
            eventPublisher.publish(
                TransferPostedEvent(transfer)
            )

            transfer
        }.handleErrorWith { error ->
            // Compensating transaction on failure
            compensateFailedTransfer(request.idempotencyKey, error)
            Either.Left(error)
        }
    }

    private fun performComplianceChecks(transfer: Transfer): Either<TransferError, ComplianceResult> {
        return complianceService.screenTransfer(transfer)
            .mapLeft { error ->
                when (error) {
                    is ComplianceError.SanctionsHit ->
                        TransferError.ComplianceViolation("Sanctions screening failed: ${error.details}")
                    is ComplianceError.AmlViolation ->
                        TransferError.ComplianceViolation("AML rules violated: ${error.details}")
                    is ComplianceError.VelocityExceeded ->
                        TransferError.VelocityLimitExceeded(error.limit, error.current)
                    else ->
                        TransferError.ComplianceViolation("Compliance check failed")
                }
            }
    }

    private fun compensateFailedTransfer(idempotencyKey: String, error: TransferError) {
        try {
            val transfer = transferRepository.findByIdempotencyKey(idempotencyKey)

            transfer?.let {
                // Release any reserved liquidity
                if (it.reservationId != null) {
                    treasuryService.releaseReservation(it.reservationId)
                }

                // Unlock FX quote if exists
                if (it.quoteId != null) {
                    fxService.unlockQuote(it.quoteId)
                }

                // Update transfer status
                it.status = TransferStatus.FAILED
                it.errorCode = error.code
                it.errorMessage = error.message
                it.failedAt = Instant.now()
                transferRepository.save(it)

                // Send failure webhook
                eventPublisher.publish(TransferFailedEvent(it, error))
            }
        } catch (e: Exception) {
            logger.error("Failed to compensate transfer", e)
            // Alert operations team for manual intervention
            alertService.sendCriticalAlert(
                "Compensation failed for transfer: $idempotencyKey",
                e
            )
        }
    }
}

// Transfer state machine
enum class TransferStatus {
    CREATED,      // Initial state
    VALIDATED,    // Business rules passed
    PROCESSING,   // Liquidity reserved, processing
    POSTED,       // Ledger updated, internal settlement complete
    SETTLING,     // External settlement initiated
    COMPLETED,    // External settlement confirmed
    FAILED,       // Transfer failed
    CANCELLED     // Transfer cancelled
}

// Strongly typed errors
sealed class TransferError(val code: String, val message: String, val isRetriable: Boolean = false) {
    data class ValidationError(val field: String, val reason: String) :
        TransferError("VALIDATION_ERROR", "Validation failed for $field: $reason", false)

    data class InsufficientLiquidity(val required: Long, val available: Long) :
        TransferError("INSUFFICIENT_LIQUIDITY", "Insufficient liquidity: need $required, have $available", true)

    data class ComplianceViolation(val details: String) :
        TransferError("COMPLIANCE_VIOLATION", details, false)

    data class VelocityLimitExceeded(val limit: Long, val current: Long) :
        TransferError("VELOCITY_LIMIT_EXCEEDED", "Velocity limit exceeded: $current > $limit", false)

    data class ExternalBankError(val bankError: String) :
        TransferError("BANK_ERROR", "Bank error: $bankError", true)
}
```

### 5.2 Ledger Service Implementation

```kotlin
@Service
class LedgerService(
    private val ledgerRepository: LedgerRepository,
    private val balanceRepository: BalanceRepository
) {

    @Transactional(isolation = Isolation.SERIALIZABLE)
    fun postTransferEntries(
        transfer: Transfer,
        reservation: LiquidityReservation,
        fxQuote: FxQuote?
    ): Either<LedgerError, List<LedgerEntry>> = transaction {
        Either.fx {
            val entries = mutableListOf<LedgerEntry>()

            // Entry 1: Debit source account
            val sourceDebit = !createLedgerEntry(
                debitAccountId = transfer.sourceAccountId,
                creditAccountId = getLiabilityAccount(transfer.sourceCurrency),
                currency = transfer.sourceCurrency,
                amountCents = transfer.sourceAmountCents,
                transferId = transfer.id,
                entryType = EntryType.SOURCE_DEBIT
            )
            entries.add(sourceDebit)

            // Entry 2: Credit destination account (or pool for external)
            val destinationCredit = !createLedgerEntry(
                debitAccountId = getLiabilityAccount(transfer.destinationCurrency),
                creditAccountId = transfer.destinationAccountId ?: getPoolAccount(transfer.destinationCurrency),
                currency = transfer.destinationCurrency,
                amountCents = transfer.destinationAmountCents,
                transferId = transfer.id,
                entryType = EntryType.DESTINATION_CREDIT,
                fxRate = fxQuote?.rate
            )
            entries.add(destinationCredit)

            // Entry 3: FX P&L if applicable
            if (fxQuote != null) {
                val fxPnl = calculateFxPnl(fxQuote)
                if (fxPnl != 0L) {
                    val pnlEntry = !createLedgerEntry(
                        debitAccountId = if (fxPnl > 0) getFxExpenseAccount() else getFxRevenueAccount(),
                        creditAccountId = if (fxPnl > 0) getFxRevenueAccount() else getFxExpenseAccount(),
                        currency = Currency.USD,
                        amountCents = abs(fxPnl),
                        transferId = transfer.id,
                        entryType = EntryType.FX_PNL
                    )
                    entries.add(pnlEntry)
                }
            }

            // Entry 4: Transaction fee
            val feeEntry = !createLedgerEntry(
                debitAccountId = transfer.sourceAccountId,
                creditAccountId = getFeeRevenueAccount(),
                currency = transfer.sourceCurrency,
                amountCents = transfer.feeCents,
                transferId = transfer.id,
                entryType = EntryType.TRANSACTION_FEE
            )
            entries.add(feeEntry)

            // Update balances atomically
            !updateBalances(entries)

            // Verify ledger integrity
            !verifyLedgerIntegrity(entries)

            entries
        }
    }

    private fun createLedgerEntry(
        debitAccountId: UUID,
        creditAccountId: UUID,
        currency: Currency,
        amountCents: Long,
        transferId: UUID,
        entryType: EntryType,
        fxRate: BigDecimal? = null
    ): Either<LedgerError, LedgerEntry> = Either.fx {
        // Get next sequence number (critical for append-only log)
        val sequenceNumber = !getNextSequenceNumber()

        // Create immutable entry
        val entry = LedgerEntry(
            id = UUID.randomUUID(),
            sequenceNumber = sequenceNumber,
            entryTime = Instant.now(),
            debitAccountId = debitAccountId,
            creditAccountId = creditAccountId,
            currency = currency,
            amountCents = amountCents,
            fxRate = fxRate,
            transferId = transferId,
            entryType = entryType,
            checksum = calculateChecksum(/* entry data */)
        )

        // Persist entry
        !ledgerRepository.save(entry)

        entry
    }

    private fun updateBalances(entries: List<LedgerEntry>): Either<LedgerError, Unit> = Either.fx {
        entries.forEach { entry ->
            // Update debit account balance
            !updateAccountBalance(
                accountId = entry.debitAccountId,
                currency = entry.currency,
                amountCents = -entry.amountCents // Negative for debit
            )

            // Update credit account balance
            !updateAccountBalance(
                accountId = entry.creditAccountId,
                currency = entry.currency,
                amountCents = entry.amountCents // Positive for credit
            )
        }
    }

    @Retryable(value = [OptimisticLockException::class], maxAttempts = 3)
    private fun updateAccountBalance(
        accountId: UUID,
        currency: Currency,
        amountCents: Long
    ): Either<LedgerError, Balance> = transaction {
        val balance = balanceRepository.findByAccountIdAndCurrency(accountId, currency)
            ?: Balance(
                accountId = accountId,
                currency = currency,
                availableBalanceCents = 0,
                pendingBalanceCents = 0
            )

        balance.availableBalanceCents += amountCents
        balance.version++ // Optimistic locking
        balance.updatedAt = Instant.now()

        balanceRepository.save(balance)
            .toEither()
            .mapLeft { LedgerError.BalanceUpdateFailed(it.message) }
    }
}
```

### 5.3 Treasury Service Implementation

```kotlin
@Service
class TreasuryService(
    private val poolRepository: LiquidityPoolRepository,
    private val reservationRepository: ReservationRepository,
    private val rebalancingService: RebalancingService,
    private val alertService: AlertService
) {

    @Retryable(value = [OptimisticLockException::class], maxAttempts = 3)
    fun reserveLiquidity(
        currency: Currency,
        amountCents: Long,
        transferId: UUID,
        country: Country = Country.fromCurrency(currency)
    ): Either<LiquidityError, LiquidityReservation> = transaction {
        Either.fx {
            // Get pool with lock
            val pool = !getPoolWithLock(currency, country)

            // Check available liquidity
            if (pool.availableBalanceCents < amountCents) {
                // Try emergency rebalancing
                val rebalanced = !attemptEmergencyRebalancing(pool, amountCents)
                if (!rebalanced) {
                    return@fx Either.Left(
                        LiquidityError.InsufficientFunds(
                            required = amountCents,
                            available = pool.availableBalanceCents
                        )
                    )
                }
            }

            // Check if this would breach thresholds
            val remainingAfterReservation = pool.availableBalanceCents - amountCents
            val utilizationPercentage = calculateUtilization(pool, remainingAfterReservation)

            // Handle threshold impacts
            when {
                remainingAfterReservation < pool.minThresholdCents -> {
                    alertService.sendCriticalAlert(
                        "URGENT: ${currency} pool approaching depletion. Available: $remainingAfterReservation"
                    )
                    rebalancingService.triggerEmergencyRebalancing(currency, country)
                }
                utilizationPercentage > 80 -> {
                    alertService.sendAlert(
                        "High liquidity utilization: ${utilizationPercentage}% for ${currency}"
                    )
                    rebalancingService.scheduleRebalancing(currency, country, Priority.HIGH)
                }
                utilizationPercentage > 60 -> {
                    rebalancingService.scheduleRebalancing(currency, country, Priority.NORMAL)
                }
            }

            // Create reservation
            val reservation = LiquidityReservation(
                id = UUID.randomUUID(),
                poolId = pool.id,
                transferId = transferId,
                currency = currency,
                amountCents = amountCents,
                expiresAt = Instant.now().plus(Duration.ofMinutes(5)),
                status = ReservationStatus.ACTIVE
            )

            // Update pool atomically
            pool.availableBalanceCents -= amountCents
            pool.reservedBalanceCents += amountCents
            pool.version++ // Optimistic lock
            pool.updatedAt = Instant.now()

            !poolRepository.save(pool)
            !reservationRepository.save(reservation)

            // Publish metrics
            publishLiquidityMetrics(pool, reservation)

            reservation
        }
    }

    fun consumeReservation(reservationId: UUID): Either<LiquidityError, Unit> = transaction {
        Either.fx {
            val reservation = !reservationRepository.findById(reservationId)
                .toEither { LiquidityError.ReservationNotFound }

            if (reservation.status != ReservationStatus.ACTIVE) {
                return@fx Either.Left(LiquidityError.ReservationAlreadyConsumed)
            }

            val pool = !poolRepository.findById(reservation.poolId)
                .toEither { LiquidityError.PoolNotFound }

            // Move from reserved to consumed (money has left the pool)
            pool.reservedBalanceCents -= reservation.amountCents
            pool.version++
            pool.updatedAt = Instant.now()

            reservation.status = ReservationStatus.CONSUMED
            reservation.consumedAt = Instant.now()

            !poolRepository.save(pool)
            !reservationRepository.save(reservation)
        }
    }

    // Predictive liquidity management
    fun predictLiquidityNeeds(): LiquidityForecast {
        val historicalData = getHistoricalTransferData(Period.ofDays(30))
        val currentTrends = analyzeCurrentTrends()
        val seasonalPatterns = identifySeasonalPatterns(historicalData)

        // ML model for prediction (simplified)
        val predictions = mapOf(
            Currency.USD to PredictedDemand(
                next1Hour = calculateDemand(historicalData, Currency.USD, Duration.ofHours(1)),
                next24Hours = calculateDemand(historicalData, Currency.USD, Duration.ofDays(1)),
                next7Days = calculateDemand(historicalData, Currency.USD, Duration.ofDays(7))
            ),
            Currency.CAD to PredictedDemand(
                next1Hour = calculateDemand(historicalData, Currency.CAD, Duration.ofHours(1)),
                next24Hours = calculateDemand(historicalData, Currency.CAD, Duration.ofDays(1)),
                next7Days = calculateDemand(historicalData, Currency.CAD, Duration.ofDays(7))
            )
        )

        val recommendations = generateRebalancingRecommendations(predictions, getCurrentPoolLevels())

        return LiquidityForecast(
            predictions = predictions,
            recommendations = recommendations,
            confidence = calculateConfidenceLevel(historicalData),
            nextRebalanceWindow = calculateOptimalRebalanceTime()
        )
    }
}

// Rebalancing service for automated liquidity management
@Service
class RebalancingService(
    private val bankConnectorService: BankConnectorService,
    private val fxService: FxService,
    private val treasuryService: TreasuryService
) {

    @Scheduled(cron = "0 */15 * * * *") // Every 15 minutes
    fun checkAndRebalance() {
        Currency.values().forEach { currency ->
            Country.values().forEach { country ->
                val pool = treasuryService.getPool(currency, country)

                if (shouldRebalance(pool)) {
                    executeRebalancing(pool)
                }
            }
        }
    }

    private fun executeRebalancing(pool: LiquidityPool): Either<RebalancingError, RebalancingResult> {
        return Either.fx {
            val targetBalance = pool.targetBalanceCents
            val currentBalance = pool.availableBalanceCents + pool.reservedBalanceCents
            val delta = targetBalance - currentBalance

            when {
                delta > 0 -> {
                    // Need to add liquidity
                    !addLiquidity(pool, delta)
                }
                delta < 0 -> {
                    // Excess liquidity, can withdraw
                    !withdrawExcessLiquidity(pool, -delta)
                }
                else -> {
                    RebalancingResult(
                        action = RebalancingAction.NO_ACTION,
                        amountCents = 0
                    )
                }
            }
        }
    }
}
```

---

## 6. Practical Payment Flows & Sequence Diagrams

### 6.1 Institution-to-Institution Transfer (Bank to Fintech)

```mermaid
sequenceDiagram
    participant Bank as TD Bank (Canada)
    participant APEX as APEX Rail
    participant Compliance as Compliance Service
    participant Ledger as Ledger Service
    participant Treasury as Treasury Service
    participant FX as FX Service
    participant Settlement as Settlement Service
    participant Fintech as Stripe (US)

    # Transfer initiation
    Bank->>APEX: POST /v1/transfers (ISO 20022 pacs.008)
    Note over Bank,APEX: CAD $10,000 → USD for merchant payout

    APEX->>APEX: Validate message signature & format
    APEX->>Compliance: Screen transfer (parallel)

    # Compliance checks
    Compliance->>Compliance: Check sanctions lists
    Compliance->>Compliance: Apply AML rules
    Compliance->>Compliance: Verify velocity limits
    Compliance-->>APEX: Compliance passed

    # FX rate locking
    APEX->>FX: Get CAD/USD rate
    FX->>FX: Aggregate from 3 providers
    FX-->>APEX: Rate: 0.7456, Markup: 15bps
    APEX->>FX: Lock rate for 5 minutes

    # Liquidity reservation
    APEX->>Treasury: Reserve USD liquidity
    Treasury->>Treasury: Check USD pool: $8.2M available
    Treasury->>Treasury: Reserve $7,441.75 USD
    Treasury-->>APEX: Reservation confirmed

    # Ledger posting
    APEX->>Ledger: Post double-entry
    Ledger->>Ledger: Debit: TD Bank CAD account
    Ledger->>Ledger: Credit: Stripe USD account
    Ledger->>Ledger: Record FX P&L
    Ledger-->>APEX: Entries posted, Balance updated

    # Response to bank
    APEX-->>Bank: pacs.002 (Accepted, Processing)

    # Settlement phase
    APEX->>Settlement: Initiate USD transfer to Stripe
    Settlement->>Settlement: Queue ACH credit to Stripe

    # Async settlement processing
    Settlement-->>Stripe: ACH credit initiated
    Note over Settlement,Stripe: Settlement in 2-3 hours (same-day ACH)

    # Status update
    APEX->>Bank: pacs.002 (Transfer completed)
    APEX->>Fintech: Webhook: transfer.completed

    # Final settlement confirmation
    Stripe-->>Settlement: ACH received
    Settlement-->>APEX: Settlement confirmed
    APEX->>Treasury: Consume reservation

    Note over APEX: Total time: 8 seconds internal, 3 hours external
```

### 6.2 Cross-Border Payroll Payment (Rippling to Canadian Employees)

```mermaid
sequenceDiagram
    participant Rippling as Rippling (Payroll Platform)
    participant APEX as APEX System
    participant Validation as Validation Service
    participant Batch as Batch Processor
    participant Treasury as Treasury
    participant Banks as Canadian Banks
    participant Employee as Employees

    # Batch payroll submission
    Rippling->>APEX: POST /v1/batch/transfers
    Note over Rippling,APEX: 500 employees, USD $500K → CAD

    APEX->>Validation: Validate batch
    Validation->>Validation: Check file format
    Validation->>Validation: Validate all accounts
    Validation->>Validation: Sum totals
    Validation-->>APEX: 497 valid, 3 invalid

    # Pre-flight checks
    APEX->>Treasury: Check USD liquidity for $500K
    Treasury-->>APEX: Sufficient liquidity

    APEX->>APEX: Calculate total CAD needed: $665K
    APEX->>Treasury: Reserve CAD $665K
    Treasury-->>APEX: Reserved

    # Batch processing
    APEX->>Batch: Process valid transfers

    par Parallel processing
        Batch->>Banks: EFT to TD Bank employees (180)
        and
        Batch->>Banks: EFT to RBC employees (150)
        and
        Batch->>Banks: Interac to others (167)
    end

    # Real-time status updates
    loop Every 30 seconds
        Banks-->>Batch: Status updates
        Batch-->>APEX: Update transfer statuses
        APEX-->>Rippling: Webhook: batch.progress
    end

    # Settlement completion
    Banks-->>Employee: Funds credited
    Batch-->>APEX: Batch complete: 497 success, 3 failed

    # Final reporting
    APEX->>Rippling: Batch completion report
    Note over APEX,Rippling: CSV with all transaction IDs

    Note over APEX: Batch processing time: 4 minutes for 497 transfers
```

### 6.3 Marketplace Seller Payout (Shopify to International Sellers)

```mermaid
sequenceDiagram
    participant Shopify as Shopify Platform
    participant APEX as APEX Rail
    participant ML as ML Risk Engine
    participant Platform as Platform Balance
    participant Settlement as Settlement Engine
    participant Seller as Seller Bank (Canada)

    # Daily payout run
    Shopify->>APEX: GET /v1/quotes (USD to CAD)
    APEX-->>Shopify: Rate: 1.3441, Fee: $0.25

    Shopify->>APEX: POST /v1/transfers/bulk
    Note over Shopify,APEX: 1,200 seller payouts, $1.8M total

    # Risk assessment with ML
    APEX->>ML: Assess transfer risk
    ML->>ML: Pattern analysis
    ML->>ML: Velocity checks
    ML->>ML: Behavioral scoring
    ML-->>APEX: Risk scores assigned

    # Platform balance management
    APEX->>Platform: Check Shopify USD balance
    Platform-->>APEX: Balance: $2.1M
    APEX->>Platform: Debit $1.8M

    # Optimized settlement
    APEX->>Settlement: Group by receiving bank
    Settlement->>Settlement: TD Bank: 400 transfers
    Settlement->>Settlement: RBC: 350 transfers
    Settlement->>Settlement: Others: 450 transfers

    # Bulk settlement execution
    Settlement->>Seller: Bulk EFT file to TD
    Settlement->>Seller: Bulk EFT file to RBC
    Settlement->>Seller: Individual transfers to others

    # Real-time notifications
    par Webhook notifications
        APEX->>Shopify: transfer.posted (immediate)
        and
        Settlement-->>Shopify: transfer.settling (per bank)
        and
        Seller-->>Settlement: settlement.confirmed
        Settlement-->>Shopify: transfer.completed
    end

    Note over APEX: Bulk optimization: 1,200 transfers → 52 bank files
```

### 6.4 Settlement Failure & Recovery Flow

```mermaid
sequenceDiagram
    participant Client as Client Institution
    participant APEX as APEX System
    participant Ledger as Ledger
    participant Bank as External Bank
    participant Recovery as Recovery Service
    participant Ops as Operations Team

    # Normal transfer flow
    Client->>APEX: Create transfer $5,000
    APEX->>Ledger: Post entries
    APEX->>Bank: Initiate ACH debit
    Bank-->>APEX: ACH accepted

    # Settlement failure occurs
    Note over Bank: 2 days later...
    Bank->>APEX: ACH Return (R01 - NSF)

    # Automated recovery process
    APEX->>Recovery: Handle return R01
    Recovery->>Ledger: Reverse entries
    Recovery->>Client: Webhook: transfer.returned

    # Recovery decision tree
    alt Retry eligible (first NSF)
        Recovery->>Recovery: Wait 24 hours
        Recovery->>Bank: Retry ACH debit
        Bank-->>Recovery: Success
        Recovery->>Ledger: Re-post entries
        Recovery->>Client: Transfer recovered
    else Multiple failures
        Recovery->>Recovery: Mark unrecoverable
        Recovery->>Ops: Alert: Manual review needed
        Ops->>Client: Contact for resolution

        alt Client provides new account
            Client->>APEX: Update payment method
            APEX->>Bank: New ACH debit
            Bank-->>APEX: Success
        else Write-off required
            Ops->>Ledger: Post write-off entry
            Ops->>Recovery: Close case
        end
    end

    Note over APEX: Recovery SLA: 95% recovered within 48 hours
```

### 6.5 Liquidity Crisis Management Flow

```mermaid
sequenceDiagram
    participant Transfer as Transfer Engine
    participant Treasury as Treasury Service
    participant Alert as Alert System
    participant Ops as Operations Team
    participant Banks as Partner Banks
    participant Credit as Credit Facility

    # High volume period starts
    Transfer->>Treasury: Reserve $2M USD
    Treasury->>Treasury: Current: $3M, After: $1M
    Treasury-->>Transfer: Reserved (WARNING: Low balance)

    # Threshold breach
    Transfer->>Treasury: Reserve $1.5M USD
    Treasury->>Treasury: Insufficient (Need $1.5M, Have $1M)
    Treasury->>Alert: CRITICAL: USD liquidity crisis

    # Immediate response
    Alert->>Ops: Page on-call treasurer
    Alert->>Transfer: Activate throttling mode
    Transfer->>Transfer: Reduce approval rate 50%

    # Emergency rebalancing
    par Emergency funding
        Ops->>Banks: Wire $5M from reserve account
        Banks-->>Treasury: Wire initiated (30 min ETA)
    and
        Ops->>Credit: Draw $3M from credit line
        Credit-->>Treasury: Funds available immediately
    and
        Treasury->>Treasury: Sell CAD reserves for USD
        Treasury->>Treasury: Convert CAD $2M → USD $1.5M
    end

    # Recovery
    Treasury->>Treasury: USD balance restored: $5.5M
    Treasury->>Alert: Crisis resolved
    Alert->>Transfer: Resume normal operations
    Transfer->>Transfer: Remove throttling

    # Post-crisis analysis
    Ops->>Ops: Review liquidity forecast model
    Ops->>Treasury: Increase USD target to $10M
    Treasury->>Banks: Schedule daily sweeps

    Note over Treasury: Crisis duration: 18 minutes, Zero transfers failed
```

---

## 7. Data Architecture & Models

### 7.1 Complete Database Schema

```sql
-- Core domain enum types
CREATE TYPE currency_code AS ENUM ('USD', 'CAD', 'EUR', 'GBP');
CREATE TYPE country_code AS ENUM ('US', 'CA', 'GB', 'EU');
CREATE TYPE transfer_status AS ENUM ('created', 'validated', 'processing', 'posted', 'settling', 'completed', 'failed', 'cancelled');
CREATE TYPE participant_type AS ENUM ('bank', 'fintech', 'platform', 'credit_union', 'payment_processor');
CREATE TYPE account_type AS ENUM ('platform_balance', 'bank_account', 'liquidity_pool', 'operational', 'revenue');

-- Participants (Financial Institutions)
CREATE TABLE participants (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    participant_id VARCHAR(255) UNIQUE NOT NULL,
    institution_name VARCHAR(255) NOT NULL,
    institution_type participant_type NOT NULL,
    country country_code NOT NULL,

    -- Authentication
    api_key_hash VARCHAR(255),
    certificate_thumbprint VARCHAR(255),
    oauth_client_id VARCHAR(255),
    oauth_client_secret_hash VARCHAR(255),

    -- Compliance
    kyb_status VARCHAR(50) DEFAULT 'pending',
    regulatory_licenses JSONB DEFAULT '[]',
    risk_score INTEGER DEFAULT 50,

    -- Limits
    daily_limit_cents BIGINT,
    monthly_limit_cents BIGINT,
    per_transfer_limit_cents BIGINT,

    -- Status
    status VARCHAR(50) DEFAULT 'pending_approval',
    onboarding_date DATE,
    approved_by UUID,
    approved_at TIMESTAMPTZ,

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW(),
    metadata JSONB DEFAULT '{}',

    -- Indexes
    INDEX idx_participants_status (status),
    INDEX idx_participants_type (institution_type),
    INDEX idx_participants_country (country)
);

-- Accounts (Internal ledger accounts)
CREATE TABLE accounts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    external_id VARCHAR(255) UNIQUE NOT NULL,
    participant_id UUID REFERENCES participants(id),

    -- Account details
    account_type account_type NOT NULL,
    account_name VARCHAR(255),
    currency currency_code NOT NULL,
    country country_code NOT NULL,

    -- Status
    status VARCHAR(50) DEFAULT 'active',

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW(),
    metadata JSONB DEFAULT '{}',

    -- Indexes
    INDEX idx_accounts_participant (participant_id),
    INDEX idx_accounts_type (account_type),
    INDEX idx_accounts_currency (currency)
);

-- Balances (Current account balances with optimistic locking)
CREATE TABLE balances (
    account_id UUID REFERENCES accounts(id),
    currency currency_code NOT NULL,

    -- Balance tracking
    available_balance_cents BIGINT DEFAULT 0,
    pending_balance_cents BIGINT DEFAULT 0,
    reserved_balance_cents BIGINT DEFAULT 0,

    -- Optimistic locking
    version BIGINT DEFAULT 1,
    updated_at TIMESTAMPTZ DEFAULT NOW(),

    PRIMARY KEY (account_id, currency),

    -- Constraints
    CONSTRAINT positive_balances CHECK (
        available_balance_cents >= 0 AND
        pending_balance_cents >= 0 AND
        reserved_balance_cents >= 0
    )
);

-- Transfers (Main transaction table)
CREATE TABLE transfers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    idempotency_key VARCHAR(255) UNIQUE NOT NULL,

    -- Participants
    client_id UUID NOT NULL REFERENCES participants(id),

    -- Amounts and currencies
    source_currency currency_code NOT NULL,
    destination_currency currency_code NOT NULL,
    source_amount_cents BIGINT NOT NULL,
    destination_amount_cents BIGINT NOT NULL,
    fee_cents BIGINT DEFAULT 0,

    -- Accounts
    source_account_id UUID REFERENCES accounts(id),
    destination_account_id UUID REFERENCES accounts(id),

    -- External account details (encrypted)
    source_external_account JSONB,
    destination_external_account JSONB,

    -- FX details
    quote_id UUID REFERENCES fx_quotes(id),
    applied_fx_rate DECIMAL(10,6),
    fx_markup_bps INTEGER,

    -- Status tracking
    status transfer_status DEFAULT 'created',
    status_updated_at TIMESTAMPTZ DEFAULT NOW(),

    -- Liquidity
    reservation_id UUID,

    -- Error handling
    error_code VARCHAR(100),
    error_message TEXT,
    retry_count INTEGER DEFAULT 0,

    -- Timestamps
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW(),
    posted_at TIMESTAMPTZ,
    settled_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    failed_at TIMESTAMPTZ,

    -- Business metadata
    purpose VARCHAR(100),
    reference VARCHAR(255),
    metadata JSONB DEFAULT '{}',

    -- Indexes
    INDEX idx_transfers_client (client_id),
    INDEX idx_transfers_status (status),
    INDEX idx_transfers_created (created_at),
    INDEX idx_transfers_idempotency (idempotency_key)
);

-- Ledger entries (Immutable, append-only)
CREATE TABLE ledger_entries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sequence_number BIGSERIAL UNIQUE NOT NULL,
    entry_time TIMESTAMPTZ DEFAULT NOW(),

    -- Double-entry accounting
    debit_account_id UUID NOT NULL REFERENCES accounts(id),
    credit_account_id UUID NOT NULL REFERENCES accounts(id),

    -- Transaction details
    currency currency_code NOT NULL,
    amount_cents BIGINT NOT NULL CHECK (amount_cents > 0),
    fx_rate DECIMAL(10,6),

    -- Business context
    transfer_id UUID REFERENCES transfers(id),
    entry_type VARCHAR(50) NOT NULL,
    description TEXT,

    -- Audit & integrity
    checksum VARCHAR(64) NOT NULL,
    created_at TIMESTAMPTZ DEFAULT NOW(),
    metadata JSONB DEFAULT '{}',

    -- Indexes
    INDEX idx_ledger_sequence (sequence_number),
    INDEX idx_ledger_transfer (transfer_id),
    INDEX idx_ledger_time (entry_time),
    INDEX idx_ledger_accounts (debit_account_id, credit_account_id)
);

-- FX quotes
CREATE TABLE fx_quotes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Quote details
    from_currency currency_code NOT NULL,
    to_currency currency_code NOT NULL,
    source_amount_cents BIGINT NOT NULL,
    destination_amount_cents BIGINT NOT NULL,

    -- Rates
    mid_market_rate DECIMAL(10,6) NOT NULL,
    markup_bps INTEGER NOT NULL,
    customer_rate DECIMAL(10,6) NOT NULL,

    -- Validity
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    used_by_transfer_id UUID REFERENCES transfers(id),

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    provider_rates JSONB, -- Rates from each provider

    -- Indexes
    INDEX idx_quotes_expires (expires_at),
    INDEX idx_quotes_used (used_at)
);

-- Liquidity pools
CREATE TABLE liquidity_pools (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Pool identification
    currency currency_code NOT NULL,
    country country_code NOT NULL,
    pool_type VARCHAR(50) DEFAULT 'primary',

    -- Balance tracking (cents)
    available_balance_cents BIGINT DEFAULT 0,
    reserved_balance_cents BIGINT DEFAULT 0,
    total_balance_cents BIGINT GENERATED ALWAYS AS
        (available_balance_cents + reserved_balance_cents) STORED,

    -- Thresholds
    min_threshold_cents BIGINT NOT NULL,
    max_threshold_cents BIGINT NOT NULL,
    target_balance_cents BIGINT NOT NULL,

    -- Status
    status VARCHAR(50) DEFAULT 'active',
    last_rebalance_at TIMESTAMPTZ,

    -- Optimistic locking
    version BIGINT DEFAULT 1,
    updated_at TIMESTAMPTZ DEFAULT NOW(),
    created_at TIMESTAMPTZ DEFAULT NOW(),

    -- Metadata
    metadata JSONB DEFAULT '{}',

    -- Constraints
    UNIQUE(currency, country, pool_type),
    CONSTRAINT valid_thresholds CHECK (
        min_threshold_cents < target_balance_cents AND
        target_balance_cents < max_threshold_cents
    )
);

-- Liquidity reservations
CREATE TABLE liquidity_reservations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Reservation details
    pool_id UUID NOT NULL REFERENCES liquidity_pools(id),
    transfer_id UUID NOT NULL REFERENCES transfers(id),

    -- Amount & timing
    reserved_amount_cents BIGINT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,

    -- Status tracking
    status VARCHAR(50) DEFAULT 'active',
    consumed_at TIMESTAMPTZ,
    released_at TIMESTAMPTZ,

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW(),

    -- Constraints
    UNIQUE(transfer_id),
    INDEX idx_reservations_pool (pool_id),
    INDEX idx_reservations_status (status),
    INDEX idx_reservations_expires (expires_at)
);

-- Settlement records
CREATE TABLE settlements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transfer_id UUID NOT NULL REFERENCES transfers(id),

    -- Settlement details
    settlement_type VARCHAR(50) NOT NULL, -- 'ach', 'fednow', 'eft', 'interac'
    direction VARCHAR(50) NOT NULL, -- 'debit', 'credit'

    -- Bank details
    bank_reference VARCHAR(255),
    routing_number VARCHAR(50),
    account_number_hash VARCHAR(255),

    -- Amount
    currency currency_code NOT NULL,
    amount_cents BIGINT NOT NULL,

    -- Status tracking
    status VARCHAR(50) DEFAULT 'pending',
    initiated_at TIMESTAMPTZ DEFAULT NOW(),
    confirmed_at TIMESTAMPTZ,
    failed_at TIMESTAMPTZ,

    -- Error handling
    error_code VARCHAR(100),
    error_message TEXT,
    return_code VARCHAR(50),
    return_reason TEXT,

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW(),
    metadata JSONB DEFAULT '{}',

    -- Indexes
    INDEX idx_settlements_transfer (transfer_id),
    INDEX idx_settlements_status (status),
    INDEX idx_settlements_initiated (initiated_at)
);

-- Webhook subscriptions
CREATE TABLE webhook_subscriptions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    client_id UUID NOT NULL REFERENCES participants(id),

    -- Endpoint configuration
    endpoint_url TEXT NOT NULL,
    secret_key VARCHAR(255) NOT NULL,

    -- Event filtering
    event_types TEXT[] NOT NULL,

    -- Status
    status VARCHAR(50) DEFAULT 'active',
    consecutive_failures INTEGER DEFAULT 0,
    last_success_at TIMESTAMPTZ,
    last_failure_at TIMESTAMPTZ,

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    updated_at TIMESTAMPTZ DEFAULT NOW(),

    -- Indexes
    INDEX idx_webhook_subs_client (client_id),
    INDEX idx_webhook_subs_status (status)
);

-- Webhook deliveries
CREATE TABLE webhook_deliveries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    subscription_id UUID REFERENCES webhook_subscriptions(id),

    -- Event details
    event_id UUID NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    payload JSONB NOT NULL,

    -- Delivery tracking
    attempts INTEGER DEFAULT 0,
    max_attempts INTEGER DEFAULT 10,
    next_attempt_at TIMESTAMPTZ,

    -- Response tracking
    last_response_status INTEGER,
    last_response_body TEXT,

    -- Success/failure
    delivered_at TIMESTAMPTZ,
    failed_permanently_at TIMESTAMPTZ,

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),

    -- Indexes
    INDEX idx_webhook_del_subscription (subscription_id),
    INDEX idx_webhook_del_next_attempt (next_attempt_at),
    INDEX idx_webhook_del_delivered (delivered_at)
);

-- Compliance monitoring
CREATE TABLE compliance_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Event context
    participant_id UUID REFERENCES participants(id),
    transfer_id UUID REFERENCES transfers(id),

    -- Event details
    event_type VARCHAR(100) NOT NULL, -- 'sanctions_hit', 'aml_alert', 'velocity_exceeded'
    severity VARCHAR(50) NOT NULL, -- 'low', 'medium', 'high', 'critical'

    -- Screening results
    screening_provider VARCHAR(100),
    match_score DECIMAL(5,2),
    matched_entity TEXT,

    -- Decision
    decision VARCHAR(50), -- 'approved', 'rejected', 'manual_review'
    decision_reason TEXT,
    reviewed_by UUID,
    reviewed_at TIMESTAMPTZ,

    -- Metadata
    created_at TIMESTAMPTZ DEFAULT NOW(),
    details JSONB DEFAULT '{}',

    -- Indexes
    INDEX idx_compliance_participant (participant_id),
    INDEX idx_compliance_transfer (transfer_id),
    INDEX idx_compliance_type (event_type),
    INDEX idx_compliance_created (created_at)
);

-- Audit log (for all critical operations)
CREATE TABLE audit_log (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Actor
    actor_type VARCHAR(50) NOT NULL, -- 'system', 'user', 'participant'
    actor_id VARCHAR(255),

    -- Action
    action VARCHAR(100) NOT NULL,
    resource_type VARCHAR(50),
    resource_id VARCHAR(255),

    -- Details
    before_state JSONB,
    after_state JSONB,

    -- Context
    ip_address INET,
    user_agent TEXT,

    -- Timestamp
    created_at TIMESTAMPTZ DEFAULT NOW(),

    -- Indexes
    INDEX idx_audit_actor (actor_id),
    INDEX idx_audit_resource (resource_type, resource_id),
    INDEX idx_audit_created (created_at)
);
```

### 7.2 Data Consistency & Integrity Patterns

```kotlin
// Data consistency patterns implementation
@Component
class DataConsistencyManager {

    // Strong consistency for financial data
    @Transactional(isolation = Isolation.SERIALIZABLE)
    fun executeFinancialTransaction(operation: () -> Unit) {
        operation()
    }

    // Eventual consistency for webhooks
    fun publishEventually(event: DomainEvent) {
        kafkaProducer.send(event)
            .addCallback(
                { result -> logger.info("Event published: ${result.recordMetadata}") },
                { error -> retryQueue.add(event) }
            )
    }

    // Saga pattern for distributed transactions
    fun executeSaga(steps: List<SagaStep>): Either<SagaError, SagaResult> {
        val completedSteps = mutableListOf<SagaStep>()

        return try {
            steps.forEach { step ->
                step.execute()
                completedSteps.add(step)
            }
            Either.Right(SagaResult.Success(completedSteps))
        } catch (e: Exception) {
            // Compensate in reverse order
            completedSteps.reversed().forEach { step ->
                try {
                    step.compensate()
                } catch (compensationError: Exception) {
                    logger.error("Compensation failed for step: ${step.name}", compensationError)
                }
            }
            Either.Left(SagaError(e.message, completedSteps))
        }
    }
}

// Optimistic locking for high-contention resources
@Entity
@Table(name = "liquidity_pools")
class LiquidityPool {
    @Id
    val id: UUID = UUID.randomUUID()

    var availableBalanceCents: Long = 0
    var reservedBalanceCents: Long = 0

    @Version
    var version: Long = 0 // Optimistic lock version

    fun reserve(amountCents: Long): Either<PoolError, Unit> {
        return if (availableBalanceCents >= amountCents) {
            availableBalanceCents -= amountCents
            reservedBalanceCents += amountCents
            Either.Right(Unit)
        } else {
            Either.Left(PoolError.InsufficientFunds)
        }
    }
}

// Event sourcing for audit trail
@Component
class EventStore {

    fun append(event: DomainEvent): Either<EventStoreError, Unit> {
        val eventRecord = EventRecord(
            id = UUID.randomUUID(),
            aggregateId = event.aggregateId,
            eventType = event.javaClass.simpleName,
            eventData = objectMapper.writeValueAsString(event),
            timestamp = Instant.now(),
            version = getNextVersion(event.aggregateId)
        )

        return try {
            eventRepository.save(eventRecord)
            Either.Right(Unit)
        } catch (e: Exception) {
            Either.Left(EventStoreError.AppendFailed(e.message))
        }
    }

    fun replay(aggregateId: UUID): List<DomainEvent> {
        return eventRepository
            .findByAggregateIdOrderByVersion(aggregateId)
            .map { record ->
                objectMapper.readValue(record.eventData, DomainEvent::class.java)
            }
    }
}
```

---

## End of Part 1

This completes the first half of the comprehensive final TDD. Part 1 has covered:

1. **Executive Summary & Strategic Positioning** - Clear definition of APEX as infrastructure
2. **System Architecture Overview** - Complete technical architecture with all components
3. **Business Model & Revenue Architecture** - Detailed economics and growth strategy
4. **Complete Technical Architecture** - All microservices with responsibilities
5. **Core Service Implementation** - Detailed code for Payment Orchestrator, Ledger, and Treasury
6. **Practical Payment Flows** - Real-world sequence diagrams for all scenarios
7. **Data Architecture & Models** - Complete database schema with all tables

## Ready for Part 2?

Part 2 will cover:
- Integration patterns for different institution types
- Security & compliance implementation
- Operations, monitoring, and disaster recovery
- Testing strategy including fake bank simulator
- SDK architecture and developer experience
- MVP implementation roadmap
- Advanced features (ML, predictive analytics)
- Complete appendices with API specs and configurations

Please confirm when you're ready for Part 2 of the final TDD.