# APEX Payment Rail - Final Technical Design Document (Part 2)
## Production-Ready Infrastructure for Instant Cross-Border Payments

**Document Version:** Final 1.0 - Part 2
**Classification:** Confidential - Engineering Implementation
**Target Audience:** Engineering Teams, Financial Institutions, Strategic Partners
**Implementation Stage:** MVP + Advanced Features Ready

---

## Table of Contents - Part 2

8. [Integration Patterns & Institution-Specific Implementation](#8-integration-patterns--institution-specific-implementation)
9. [Security & Compliance Implementation](#9-security--compliance-implementation)
10. [Operations & Infrastructure](#10-operations--infrastructure)
11. [Testing Strategy & Fake Bank Simulator](#11-testing-strategy--fake-bank-simulator)
12. [SDK Architecture & Developer Experience](#12-sdk-architecture--developer-experience)
13. [MVP Implementation Roadmap](#13-mvp-implementation-roadmap)
14. [Advanced Features & ML Implementation](#14-advanced-features--ml-implementation)
15. [Appendices](#15-appendices)

---

## 8. Integration Patterns & Institution-Specific Implementation

### 8.1 Integration Architecture by Institution Type

```mermaid
graph TB
    subgraph "Traditional Banks"
        B1[Certificate Auth]
        B2[ISO 20022 Messages]
        B3[Dedicated VPN]
        B4[Batch Processing]
    end

    subgraph "Fintech Platforms (Stripe/Square)"
        F1[OAuth2 + JWT]
        F2[REST APIs]
        F3[Webhooks]
        F4[Real-time Processing]
    end

    subgraph "Payroll Companies (Rippling/Gusto)"
        P1[API Keys]
        P2[Batch APIs]
        P3[Scheduled Jobs]
        P4[Bulk Webhooks]
    end

    subgraph "Marketplaces (Shopify/Amazon)"
        M1[Platform Balances]
        M2[Seller Payouts API]
        M3[Multi-currency Support]
        M4[Revenue Sharing]
    end

    APEX[APEX Core] --> B1 & B2 & B3 & B4
    APEX --> F1 & F2 & F3 & F4
    APEX --> P1 & P2 & P3 & P4
    APEX --> M1 & M2 & M3 & M4
```

### 8.2 Bank Integration Pattern (TD, Chase, RBC)

```kotlin
// Bank-specific connector implementation
@Service
class BankIntegrationService {

    // ISO 20022 message handler for banks
    @PostMapping("/iso20022/pacs.008")
    fun handlePaymentInitiation(
        @RequestBody message: String,
        @RequestHeader("X-Certificate-CN") certificateCN: String
    ): ResponseEntity<String> {
        // Validate certificate
        val participant = validateBankCertificate(certificateCN)
            ?: return ResponseEntity.status(401).body(createPacs002(StatusCode.REJECTED_UNAUTHORIZED))

        // Parse ISO 20022 message
        val pacs008 = parseISO20022Message<Pacs008>(message)

        // Convert to internal transfer request
        val transferRequest = CreateTransferRequest(
            idempotencyKey = pacs008.messageId,
            sourceAmount = Money(pacs008.instructedAmount),
            sourceCurrency = Currency.valueOf(pacs008.instructedCurrency),
            destinationCurrency = Currency.valueOf(pacs008.settlementCurrency),
            sourceAccount = mapBankAccount(pacs008.debtor),
            destinationAccount = mapBankAccount(pacs008.creditor),
            purpose = pacs008.remittanceInformation,
            metadata = mapOf(
                "bank_reference" to pacs008.endToEndId,
                "instruction_id" to pacs008.instructionId
            )
        )

        // Process transfer
        val result = paymentOrchestrator.processTransfer(transferRequest)

        // Return ISO 20022 response
        return result.fold(
            ifLeft = { error ->
                ResponseEntity.ok(createPacs002(
                    statusCode = mapErrorToISO20022Status(error),
                    reason = error.message
                ))
            },
            ifRight = { transfer ->
                ResponseEntity.ok(createPacs002(
                    statusCode = StatusCode.ACCEPTED,
                    transferId = transfer.id.toString()
                ))
            }
        )
    }

    // Bank-specific settlement notification
    @Scheduled(cron = "0 */30 * * * *") // Every 30 minutes
    fun sendBankSettlementFiles() {
        val pendingSettlements = settlementRepository.findPendingBankSettlements()

        pendingSettlements.groupBy { it.bankId }.forEach { (bankId, settlements) ->
            val bank = participantRepository.findById(bankId)

            when (bank.settlementProtocol) {
                SettlementProtocol.SFTP -> sendSFTPBatch(bank, settlements)
                SettlementProtocol.API -> sendAPIBatch(bank, settlements)
                SettlementProtocol.SWIFT -> sendSWIFTMessages(bank, settlements)
            }
        }
    }

    private fun sendSFTPBatch(bank: Participant, settlements: List<Settlement>) {
        val batchFile = createACHBatchFile(settlements)

        sftpClient.connect(bank.sftpConfig).use { session ->
            session.upload(
                localFile = batchFile,
                remoteDir = bank.sftpConfig.inboundDir,
                filename = "APEX_${bank.id}_${timestamp()}.ach"
            )
        }

        settlements.forEach {
            it.status = SettlementStatus.SENT_TO_BANK
            it.sentAt = Instant.now()
        }
        settlementRepository.saveAll(settlements)
    }
}

// ISO 20022 message creation
class ISO20022MessageBuilder {

    fun createPacs008(transfer: Transfer): String {
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <Document xmlns="urn:iso:std:iso:20022:tech:xsd:pacs.008.001.08">
                <FIToFICstmrCdtTrf>
                    <GrpHdr>
                        <MsgId>${transfer.id}</MsgId>
                        <CreDtTm>${Instant.now()}</CreDtTm>
                        <NbOfTxs>1</NbOfTxs>
                        <SttlmInf>
                            <SttlmMtd>INDA</SttlmMtd>
                        </SttlmInf>
                    </GrpHdr>
                    <CdtTrfTxInf>
                        <PmtId>
                            <InstrId>${transfer.id}</InstrId>
                            <EndToEndId>${transfer.reference}</EndToEndId>
                        </PmtId>
                        <IntrBkSttlmAmt Ccy="${transfer.destinationCurrency}">
                            ${transfer.destinationAmountCents / 100.0}
                        </IntrBkSttlmAmt>
                        <Dbtr>
                            <Nm>${transfer.sourceAccountName}</Nm>
                            <PstlAdr>
                                <Ctry>${transfer.sourceCountry}</Ctry>
                            </PstlAdr>
                        </Dbtr>
                        <Cdtr>
                            <Nm>${transfer.destinationAccountName}</Nm>
                            <PstlAdr>
                                <Ctry>${transfer.destinationCountry}</Ctry>
                            </PstlAdr>
                        </Cdtr>
                    </CdtTrfTxInf>
                </FIToFICstmrCdtTrf>
            </Document>
        """.trimIndent()
    }
}
```

### 8.3 Fintech Platform Integration (Stripe, Square, PayPal)

```kotlin
// Stripe-like platform integration
@RestController
@RequestMapping("/api/v1/platform")
class PlatformIntegrationController {

    @PostMapping("/connect/accounts/{accountId}/transfers")
    fun createPlatformTransfer(
        @PathVariable accountId: String,
        @RequestBody request: PlatformTransferRequest,
        @RequestHeader("Authorization") token: String
    ): ResponseEntity<PlatformTransferResponse> {

        // Validate OAuth token
        val platform = validateOAuthToken(token)
            ?: return ResponseEntity.status(401).build()

        // Check platform balance
        val balance = balanceService.getBalance(platform.id, request.currency)
        if (balance.available < request.amount) {
            return ResponseEntity.badRequest().body(
                PlatformTransferResponse(
                    error = "insufficient_funds",
                    message = "Platform balance insufficient"
                )
            )
        }

        // Create transfer from platform balance
        val transfer = Transfer(
            clientId = platform.id,
            sourceType = SourceType.PLATFORM_BALANCE,
            sourceAccountId = platform.getAccountId(request.currency),
            destinationType = DestinationType.EXTERNAL_ACCOUNT,
            destinationDetails = request.destination,
            amount = request.amount,
            currency = request.currency,
            metadata = mapOf(
                "platform_account" to accountId,
                "platform_reference" to request.reference
            )
        )

        val result = paymentOrchestrator.processTransfer(transfer)

        return result.fold(
            ifLeft = { error ->
                ResponseEntity.badRequest().body(
                    PlatformTransferResponse(
                        error = error.code,
                        message = error.message
                    )
                )
            },
            ifRight = { transfer ->
                // Deduct from platform balance immediately
                balanceService.debit(
                    accountId = platform.getAccountId(request.currency),
                    amount = request.amount,
                    reference = transfer.id
                )

                ResponseEntity.ok(
                    PlatformTransferResponse(
                        id = transfer.id.toString(),
                        status = "processing",
                        amount = transfer.sourceAmountCents,
                        currency = transfer.sourceCurrency,
                        created = transfer.createdAt.epochSecond,
                        estimated_arrival = transfer.estimatedSettlement()
                    )
                )
            }
        )
    }

    // Webhook registration for platforms
    @PostMapping("/webhooks/endpoints")
    fun registerWebhook(
        @RequestBody request: WebhookRegistrationRequest,
        @RequestHeader("Authorization") token: String
    ): ResponseEntity<WebhookEndpoint> {

        val platform = validateOAuthToken(token)
            ?: return ResponseEntity.status(401).build()

        val endpoint = WebhookEndpoint(
            id = UUID.randomUUID(),
            url = request.url,
            enabledEvents = request.events ?: listOf("*"),
            secret = generateWebhookSecret(),
            platform = platform,
            status = WebhookStatus.ACTIVE
        )

        webhookService.registerEndpoint(endpoint)

        return ResponseEntity.ok(endpoint)
    }
}

// Platform-specific models
data class PlatformTransferRequest(
    val amount: Long,
    val currency: Currency,
    val destination: DestinationAccount,
    val reference: String?,
    val metadata: Map<String, Any>?
)

data class DestinationAccount(
    val type: String, // "bank_account", "debit_card", "platform_balance"
    val country: String,
    val currency: String,
    val routing: String?,
    val account: String?,
    val name: String
)
```

### 8.4 Payroll Company Integration (Rippling, Gusto, ADP)

```kotlin
// Payroll batch processing API
@RestController
@RequestMapping("/api/v1/payroll")
class PayrollIntegrationController {

    @PostMapping("/batch/create")
    fun createPayrollBatch(
        @RequestBody request: PayrollBatchRequest,
        @RequestHeader("X-API-Key") apiKey: String
    ): ResponseEntity<PayrollBatchResponse> {

        val payrollCompany = validateApiKey(apiKey)
            ?: return ResponseEntity.status(401).build()

        // Validate batch
        val validation = validatePayrollBatch(request)
        if (!validation.isValid) {
            return ResponseEntity.badRequest().body(
                PayrollBatchResponse(
                    error = "validation_failed",
                    invalid_items = validation.errors
                )
            )
        }

        // Check total liquidity needed
        val totalUSD = request.payments
            .filter { it.currency == Currency.USD }
            .sumOf { it.amount }

        val totalCAD = request.payments
            .filter { it.currency == Currency.CAD }
            .sumOf { it.amount }

        // Reserve liquidity for entire batch
        val reservations = mutableListOf<LiquidityReservation>()

        if (totalUSD > 0) {
            val usdReservation = treasuryService.reserveLiquidity(
                Currency.USD, totalUSD, request.batchId
            )
            if (usdReservation.isLeft()) {
                return ResponseEntity.badRequest().body(
                    PayrollBatchResponse(
                        error = "insufficient_liquidity",
                        message = "Cannot process batch: insufficient USD liquidity"
                    )
                )
            }
            reservations.add(usdReservation.getOrNull()!!)
        }

        if (totalCAD > 0) {
            val cadReservation = treasuryService.reserveLiquidity(
                Currency.CAD, totalCAD, request.batchId
            )
            if (cadReservation.isLeft()) {
                // Release USD reservation
                reservations.forEach { treasuryService.releaseReservation(it.id) }
                return ResponseEntity.badRequest().body(
                    PayrollBatchResponse(
                        error = "insufficient_liquidity",
                        message = "Cannot process batch: insufficient CAD liquidity"
                    )
                )
            }
            reservations.add(cadReservation.getOrNull()!!)
        }

        // Create batch record
        val batch = PayrollBatch(
            id = UUID.randomUUID(),
            externalId = request.batchId,
            payrollCompanyId = payrollCompany.id,
            payDate = request.payDate,
            totalPayments = request.payments.size,
            totalAmountCents = mapOf(
                Currency.USD to totalUSD,
                Currency.CAD to totalCAD
            ),
            status = BatchStatus.PROCESSING
        )

        payrollBatchRepository.save(batch)

        // Process payments asynchronously
        payrollBatchProcessor.processBatch(batch, request.payments)

        return ResponseEntity.accepted().body(
            PayrollBatchResponse(
                batch_id = batch.id.toString(),
                status = "processing",
                total_payments = batch.totalPayments,
                estimated_completion = Instant.now().plus(Duration.ofMinutes(5)),
                webhook_url = "${baseUrl}/payroll/batch/${batch.id}/status"
            )
        )
    }

    // Batch status endpoint
    @GetMapping("/batch/{batchId}/status")
    fun getBatchStatus(
        @PathVariable batchId: UUID,
        @RequestHeader("X-API-Key") apiKey: String
    ): ResponseEntity<BatchStatusResponse> {

        val payrollCompany = validateApiKey(apiKey)
            ?: return ResponseEntity.status(401).build()

        val batch = payrollBatchRepository.findById(batchId)
            ?: return ResponseEntity.notFound().build()

        if (batch.payrollCompanyId != payrollCompany.id) {
            return ResponseEntity.status(403).build()
        }

        val payments = payrollPaymentRepository.findByBatchId(batchId)

        return ResponseEntity.ok(
            BatchStatusResponse(
                batch_id = batch.id,
                status = batch.status,
                total_payments = batch.totalPayments,
                completed_payments = payments.count { it.status == PaymentStatus.COMPLETED },
                failed_payments = payments.count { it.status == PaymentStatus.FAILED },
                in_progress = payments.count { it.status == PaymentStatus.PROCESSING },
                details = if (request.getParameter("include_details") == "true") {
                    payments.map { payment ->
                        PaymentDetail(
                            employee_id = payment.employeeId,
                            amount = payment.amount,
                            currency = payment.currency,
                            status = payment.status,
                            error = payment.errorMessage
                        )
                    }
                } else null
            )
        )
    }
}

// Batch processor service
@Service
class PayrollBatchProcessor {

    @Async
    fun processBatch(batch: PayrollBatch, payments: List<PayrollPayment>) {
        val results = ConcurrentHashMap<String, TransferResult>()

        // Process in parallel with rate limiting
        val semaphore = Semaphore(50) // Max 50 concurrent transfers

        payments.parallelStream().forEach { payment ->
            semaphore.acquire()
            try {
                val result = processPayrollPayment(payment)
                results[payment.employeeId] = result
            } finally {
                semaphore.release()
            }
        }

        // Update batch status
        batch.status = if (results.values.all { it.isSuccess }) {
            BatchStatus.COMPLETED
        } else if (results.values.any { it.isSuccess }) {
            BatchStatus.PARTIALLY_COMPLETED
        } else {
            BatchStatus.FAILED
        }

        batch.completedAt = Instant.now()
        payrollBatchRepository.save(batch)

        // Send completion webhook
        webhookService.send(
            event = PayrollBatchCompletedEvent(
                batchId = batch.id,
                status = batch.status,
                summary = BatchSummary(
                    total = payments.size,
                    successful = results.values.count { it.isSuccess },
                    failed = results.values.count { !it.isSuccess }
                )
            )
        )
    }
}
```

### 8.5 Marketplace Integration (Shopify, Amazon, Etsy)

```kotlin
// Marketplace seller payout system
@Service
class MarketplaceIntegrationService {

    // Shopify-specific integration
    fun processShopifyPayouts(shop: ShopifyShop): Either<MarketplaceError, PayoutBatch> {

        // Get pending payouts from Shopify
        val pendingPayouts = shopifyClient.getPendingPayouts(shop.accessToken)

        // Group by currency and destination
        val payoutGroups = pendingPayouts.groupBy {
            PayoutKey(it.currency, it.destinationCountry)
        }

        // Optimize for bulk processing
        val optimizedBatches = payoutGroups.map { (key, payouts) ->
            OptimizedBatch(
                currency = key.currency,
                country = key.country,
                transfers = payouts.map { payout ->
                    Transfer(
                        sourceAccountId = shop.getPlatformAccountId(key.currency),
                        destinationDetails = payout.sellerBankAccount,
                        amount = payout.amount,
                        metadata = mapOf(
                            "shopify_payout_id" to payout.id,
                            "shop_id" to shop.id,
                            "seller_id" to payout.sellerId
                        )
                    )
                }
            )
        }

        // Process batches with optimization
        val results = optimizedBatches.map { batch ->
            processBulkTransfers(batch)
        }

        return if (results.all { it.isRight() }) {
            Either.Right(PayoutBatch(
                id = UUID.randomUUID(),
                shopId = shop.id,
                totalPayouts = pendingPayouts.size,
                status = BatchStatus.COMPLETED
            ))
        } else {
            Either.Left(MarketplaceError.BatchProcessingFailed(
                results.filter { it.isLeft() }.map { it.leftOrNull()!! }
            ))
        }
    }

    // Revenue sharing for marketplaces
    fun calculateRevenueShare(transfer: Transfer): RevenueShare {
        val marketplace = participantRepository.findById(transfer.clientId)

        return when (marketplace.revenueModel) {
            RevenueModel.PERCENTAGE -> {
                val sharePercentage = marketplace.revenueSharePercentage ?: 0.20 // 20% default
                val apexRevenue = transfer.feeCents * sharePercentage
                val marketplaceRevenue = transfer.feeCents * (1 - sharePercentage)

                RevenueShare(
                    apexRevenue = apexRevenue.toLong(),
                    partnerRevenue = marketplaceRevenue.toLong(),
                    model = RevenueModel.PERCENTAGE
                )
            }

            RevenueModel.FIXED_SPLIT -> {
                val apexFee = 15 // 15 cents to APEX
                val marketplaceFee = transfer.feeCents - apexFee

                RevenueShare(
                    apexRevenue = apexFee,
                    partnerRevenue = marketplaceFee,
                    model = RevenueModel.FIXED_SPLIT
                )
            }

            RevenueModel.VOLUME_BASED -> {
                val monthlyVolume = getMonthlyVolume(marketplace.id)
                val tier = getVolumeTier(monthlyVolume)
                val sharePercentage = tier.revenueSharePercentage

                RevenueShare(
                    apexRevenue = (transfer.feeCents * sharePercentage).toLong(),
                    partnerRevenue = (transfer.feeCents * (1 - sharePercentage)).toLong(),
                    model = RevenueModel.VOLUME_BASED,
                    tier = tier
                )
            }
        }
    }
}
```

---

## 9. Security & Compliance Implementation

### 9.1 Multi-Layer Security Architecture

```mermaid
graph TB
    subgraph "Perimeter Security"
        WAF[Web Application Firewall]
        DDoS[DDoS Protection]
        CDN[CloudFront CDN]
        GEO[Geo-blocking]
    end

    subgraph "Network Security"
        VPC[VPC Isolation]
        SG[Security Groups]
        NACL[Network ACLs]
        PEP[Private Endpoints]
    end

    subgraph "Application Security"
        AUTH[Authentication<br/>mTLS/OAuth2/API Keys]
        AUTHZ[Authorization<br/>RBAC/ABAC]
        RATE[Rate Limiting]
        VALID[Input Validation]
    end

    subgraph "Data Security"
        ENC[Encryption at Rest<br/>AES-256]
        TLS[TLS 1.3 in Transit]
        FLE[Field-Level Encryption]
        TOKEN[Tokenization]
    end

    subgraph "Compliance"
        KYB[KYB Verification]
        AML[AML Monitoring]
        SANC[Sanctions Screening]
        REPORT[Regulatory Reporting]
    end

    WAF --> VPC --> AUTH --> ENC --> KYB
```

### 9.2 Authentication & Authorization Implementation

```kotlin
// Multi-factor authentication system
@Configuration
@EnableWebSecurity
class SecurityConfiguration {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        return http
            .authorizeHttpRequests { requests ->
                requests
                    .requestMatchers("/health", "/metrics").permitAll()
                    .requestMatchers("/api/v1/**").authenticated()
                    .requestMatchers("/admin/**").hasRole("ADMIN")
                    .requestMatchers("/iso20022/**").hasAuthority("BANK_PARTICIPANT")
                    .anyRequest().denyAll()
            }
            .oauth2ResourceServer { oauth2 ->
                oauth2.jwt { jwt ->
                    jwt.decoder(jwtDecoder())
                    jwt.jwtAuthenticationConverter(customJwtConverter())
                }
            }
            .x509 { x509 ->
                x509.subjectPrincipalRegex("CN=(.*?)(?:,|$)")
                    .userDetailsService(certificateUserDetailsService())
            }
            .addFilterBefore(apiKeyAuthFilter(), UsernamePasswordAuthenticationFilter::class.java)
            .addFilterAfter(auditLoggingFilter(), SecurityContextPersistenceFilter::class.java)
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .csrf { it.disable() }
            .headers { headers ->
                headers
                    .frameOptions().deny()
                    .contentTypeOptions()
                    .httpStrictTransportSecurity { hsts ->
                        hsts.maxAgeInSeconds(31536000)
                            .includeSubdomains(true)
                            .preload(true)
                    }
                    .contentSecurityPolicy("default-src 'self'")
            }
            .build()
    }

    @Bean
    fun apiKeyAuthFilter(): ApiKeyAuthenticationFilter {
        return ApiKeyAuthenticationFilter { apiKey ->
            participantService.findByApiKey(apiKey)?.let { participant ->
                ApiKeyAuthenticationToken(
                    principal = participant.id,
                    credentials = apiKey,
                    authorities = participant.getAuthorities()
                )
            }
        }
    }
}

// Rate limiting implementation
@Component
class RateLimitingService {

    private val limiters = ConcurrentHashMap<String, RateLimiter>()

    fun checkRateLimit(clientId: String, endpoint: String): Either<RateLimitError, RateLimitStatus> {
        val key = "$clientId:$endpoint"
        val limiter = limiters.computeIfAbsent(key) {
            createRateLimiter(clientId, endpoint)
        }

        return if (limiter.tryAcquire()) {
            Either.Right(RateLimitStatus(
                allowed = true,
                remaining = limiter.availablePermits,
                resetAt = calculateResetTime(limiter)
            ))
        } else {
            Either.Left(RateLimitError(
                message = "Rate limit exceeded",
                retryAfter = limiter.estimateNextPermitTime()
            ))
        }
    }

    private fun createRateLimiter(clientId: String, endpoint: String): RateLimiter {
        val participant = participantRepository.findById(clientId)
        val tier = participant?.tier ?: Tier.STANDARD

        val rateLimit = when (endpoint) {
            "/api/v1/transfers" -> tier.transfersPerMinute
            "/api/v1/quotes" -> tier.quotesPerMinute
            "/api/v1/batch/*" -> tier.batchesPerHour
            else -> tier.defaultRequestsPerMinute
        }

        return RateLimiter.create(rateLimit.toDouble())
    }
}
```

### 9.3 Compliance Engine Implementation

```kotlin
// Real-time compliance monitoring
@Service
class ComplianceEngine {

    fun screenTransfer(transfer: Transfer): Either<ComplianceError, ComplianceResult> {
        return Either.fx {
            // Parallel compliance checks
            val sanctionsResult = !checkSanctions(transfer)
            val amlResult = !runAMLRules(transfer)
            val velocityResult = !checkVelocityLimits(transfer)
            val behavioralResult = !analyzeBehavior(transfer)

            // Calculate risk score
            val riskScore = calculateRiskScore(
                sanctionsResult,
                amlResult,
                velocityResult,
                behavioralResult
            )

            // Determine action
            val action = when {
                riskScore > 80 -> ComplianceAction.REJECT
                riskScore > 60 -> ComplianceAction.MANUAL_REVIEW
                riskScore > 40 -> ComplianceAction.ENHANCED_MONITORING
                else -> ComplianceAction.APPROVE
            }

            // File SAR if needed
            if (shouldFileSAR(riskScore, amlResult)) {
                filesSuspiciousActivityReport(transfer, amlResult)
            }

            ComplianceResult(
                action = action,
                riskScore = riskScore,
                sanctionsResult = sanctionsResult,
                amlResult = amlResult,
                requiresDocumentation = action == ComplianceAction.MANUAL_REVIEW
            )
        }
    }

    private fun checkSanctions(transfer: Transfer): Either<ComplianceError, SanctionsResult> {
        // Check multiple sanctions lists
        val lists = listOf(
            "OFAC", "UN", "EU", "OSFI", "UK_HMT"
        )

        val results = lists.map { list ->
            sanctionsProvider.screen(
                name = transfer.originatorName,
                country = transfer.originatorCountry,
                list = list
            )
        }

        val matches = results.filter { it.hasMatch }

        return if (matches.isNotEmpty()) {
            Either.Right(SanctionsResult(
                hasMatch = true,
                matchedLists = matches.map { it.list },
                matchScore = matches.maxOf { it.score },
                requiresReview = true
            ))
        } else {
            Either.Right(SanctionsResult(
                hasMatch = false,
                matchScore = 0.0
            ))
        }
    }

    private fun runAMLRules(transfer: Transfer): Either<ComplianceError, AMLResult> {
        val rules = listOf(
            HighValueTransactionRule(threshold = 10000_00),
            RapidMovementRule(windowMinutes = 60),
            StructuringRule(threshold = 10000_00, count = 3),
            UnusualPatternRule(),
            GeographicRiskRule(),
            VelocityRule(dailyLimit = 50000_00, monthlyLimit = 500000_00)
        )

        val violations = rules.mapNotNull { rule ->
            rule.evaluate(transfer)?.let { violation ->
                RuleViolation(
                    ruleName = rule.name,
                    severity = rule.severity,
                    description = violation
                )
            }
        }

        return Either.Right(AMLResult(
            violations = violations,
            riskLevel = if (violations.isEmpty()) {
                RiskLevel.LOW
            } else {
                violations.maxOf { it.severity }
            }
        ))
    }

    // Machine learning fraud detection
    private fun analyzeBehavior(transfer: Transfer): Either<ComplianceError, BehavioralAnalysis> {
        val features = extractFeatures(transfer)
        val prediction = mlFraudModel.predict(features)

        return Either.Right(BehavioralAnalysis(
            fraudProbability = prediction.probability,
            anomalyScore = prediction.anomalyScore,
            riskFactors = prediction.topFeatures.map { feature ->
                RiskFactor(
                    name = feature.name,
                    contribution = feature.importance,
                    value = feature.value
                )
            },
            requiresReview = prediction.probability > 0.7
        ))
    }
}

// Regulatory reporting
@Service
class RegulatoryReportingService {

    @Scheduled(cron = "0 0 2 * * *") // Daily at 2 AM
    fun generateDailyReports() {
        val yesterday = LocalDate.now().minusDays(1)

        // FinCEN reporting (US)
        generateFinCENReport(yesterday)

        // FINTRAC reporting (Canada)
        generateFINTRACReport(yesterday)

        // Large transaction reports
        generateLargeTransactionReport(yesterday)

        // Suspicious activity reports
        generateSARReport(yesterday)
    }

    fun fileSuspiciousActivityReport(transfer: Transfer, reason: String) {
        val sar = SuspiciousActivityReport(
            reportId = UUID.randomUUID(),
            transferId = transfer.id,
            filingDate = LocalDate.now(),
            suspectName = transfer.originatorName,
            suspectCountry = transfer.originatorCountry,
            transactionAmount = transfer.sourceAmountCents,
            transactionCurrency = transfer.sourceCurrency,
            suspiciousActivity = reason,
            narrativeDescription = generateNarrative(transfer, reason)
        )

        // File with FinCEN
        if (transfer.sourceCurrency == Currency.USD ||
            transfer.destinationCurrency == Currency.USD) {
            finCENClient.fileSAR(sar)
        }

        // File with FINTRAC
        if (transfer.sourceCurrency == Currency.CAD ||
            transfer.destinationCurrency == Currency.CAD) {
            fintracClient.fileSTR(sar)
        }

        sarRepository.save(sar)
    }
}
```

### 9.4 Data Protection & Encryption

```kotlin
// Field-level encryption for PII
@Component
class EncryptionService {

    private val encryptor = AESEncryptor(keyManagementService)

    fun encryptSensitiveData(data: SensitiveData): EncryptedData {
        return EncryptedData(
            accountNumber = encryptor.encrypt(data.accountNumber),
            routingNumber = encryptor.encrypt(data.routingNumber),
            accountHolderName = encryptor.encrypt(data.accountHolderName),
            dateOfBirth = data.dateOfBirth?.let { encryptor.encrypt(it) },
            ssn = data.ssn?.let { encryptor.encrypt(it) },
            keyVersion = encryptor.currentKeyVersion()
        )
    }

    fun decryptSensitiveData(encrypted: EncryptedData): SensitiveData {
        val decryptor = encryptor.withKeyVersion(encrypted.keyVersion)

        return SensitiveData(
            accountNumber = decryptor.decrypt(encrypted.accountNumber),
            routingNumber = decryptor.decrypt(encrypted.routingNumber),
            accountHolderName = decryptor.decrypt(encrypted.accountHolderName),
            dateOfBirth = encrypted.dateOfBirth?.let { decryptor.decrypt(it) },
            ssn = encrypted.ssn?.let { decryptor.decrypt(it) }
        )
    }
}

// Key rotation
@Service
class KeyRotationService {

    @Scheduled(cron = "0 0 0 1 */3 *") // Every 3 months
    fun rotateEncryptionKeys() {
        val newKey = generateNewKey()

        // Re-encrypt all sensitive data with new key
        val encryptedRecords = repository.findAllWithEncryptedData()

        encryptedRecords.forEach { record ->
            val decrypted = decryptWithOldKey(record.encryptedData)
            val reencrypted = encryptWithNewKey(decrypted, newKey)
            record.encryptedData = reencrypted
            record.keyVersion = newKey.version
            repository.save(record)
        }

        // Mark old key as retired (keep for emergency decryption)
        keyManagementService.retireKey(oldKey)
        keyManagementService.activateKey(newKey)
    }
}
```

---

## 10. Operations & Infrastructure

### 10.1 Deployment Architecture

```mermaid
graph TB
    subgraph "Production Environment"
        subgraph "US-East-1 (Primary)"
            USE1_ALB[Application Load Balancer]
            USE1_EKS[EKS Cluster]
            USE1_RDS[RDS PostgreSQL Multi-AZ]
            USE1_REDIS[ElastiCache Redis]
            USE1_S3[S3 Buckets]
        end

        subgraph "CA-Central-1 (DR)"
            CAC1_ALB[Application Load Balancer]
            CAC1_EKS[EKS Cluster - Standby]
            CAC1_RDS[RDS Read Replica]
            CAC1_REDIS[ElastiCache Redis]
            CAC1_S3[S3 Cross-Region Replica]
        end
    end

    subgraph "Global Services"
        R53[Route 53 DNS]
        CF[CloudFront CDN]
        WAF[AWS WAF]
        KMS[AWS KMS]
    end

    R53 --> USE1_ALB
    R53 -.->|Failover| CAC1_ALB
    CF --> USE1_ALB
    USE1_RDS -->|Replication| CAC1_RDS
    USE1_S3 -->|Cross-Region| CAC1_S3
```

### 10.2 Kubernetes Deployment Configuration

```yaml
# Payment Orchestrator Deployment
apiVersion: apps/v1
kind: Deployment
metadata:
  name: payment-orchestrator
  namespace: apex-production
spec:
  replicas: 5
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxSurge: 2
      maxUnavailable: 1
  selector:
    matchLabels:
      app: payment-orchestrator
  template:
    metadata:
      labels:
        app: payment-orchestrator
        version: v1.0.0
    spec:
      serviceAccountName: payment-orchestrator-sa

      # Anti-affinity for high availability
      affinity:
        podAntiAffinity:
          requiredDuringSchedulingIgnoredDuringExecution:
          - labelSelector:
              matchExpressions:
              - key: app
                operator: In
                values:
                - payment-orchestrator
            topologyKey: kubernetes.io/hostname

      containers:
      - name: payment-orchestrator
        image: apex/payment-orchestrator:1.0.0

        # Resource limits
        resources:
          requests:
            memory: "2Gi"
            cpu: "1000m"
          limits:
            memory: "4Gi"
            cpu: "2000m"

        # Health checks
        livenessProbe:
          httpGet:
            path: /actuator/health/liveness
            port: 8080
          initialDelaySeconds: 60
          periodSeconds: 10
          failureThreshold: 3

        readinessProbe:
          httpGet:
            path: /actuator/health/readiness
            port: 8080
          initialDelaySeconds: 30
          periodSeconds: 5

        # Environment configuration
        env:
        - name: SPRING_PROFILES_ACTIVE
          value: "production,kubernetes"
        - name: DB_HOST
          valueFrom:
            secretKeyRef:
              name: database-credentials
              key: host
        - name: DB_PASSWORD
          valueFrom:
            secretKeyRef:
              name: database-credentials
              key: password
        - name: REDIS_HOST
          valueFrom:
            configMapKeyRef:
              name: redis-config
              key: host

        # Volume mounts
        volumeMounts:
        - name: config
          mountPath: /app/config
          readOnly: true
        - name: certificates
          mountPath: /app/certs
          readOnly: true

      volumes:
      - name: config
        configMap:
          name: payment-orchestrator-config
      - name: certificates
        secret:
          secretName: payment-orchestrator-certs

---
# Horizontal Pod Autoscaler
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: payment-orchestrator-hpa
  namespace: apex-production
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: payment-orchestrator
  minReplicas: 5
  maxReplicas: 50
  metrics:
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70
  - type: Resource
    resource:
      name: memory
      target:
        type: Utilization
        averageUtilization: 80
  - type: Pods
    pods:
      metric:
        name: transfer_processing_rate
      target:
        type: AverageValue
        averageValue: "100"
  behavior:
    scaleUp:
      stabilizationWindowSeconds: 60
      policies:
      - type: Percent
        value: 100
        periodSeconds: 60
      - type: Pods
        value: 5
        periodSeconds: 60
    scaleDown:
      stabilizationWindowSeconds: 300
      policies:
      - type: Percent
        value: 10
        periodSeconds: 60
```

### 10.3 Monitoring & Observability

```kotlin
// Comprehensive monitoring implementation
@Configuration
class MonitoringConfiguration {

    @Bean
    fun customMetrics(): MeterBinder {
        return MeterBinder { registry ->
            // Business metrics
            Gauge.builder("apex.liquidity.usd", liquidityService) { service ->
                service.getPoolBalance(Currency.USD).toDouble()
            }.register(registry)

            Gauge.builder("apex.liquidity.cad", liquidityService) { service ->
                service.getPoolBalance(Currency.CAD).toDouble()
            }.register(registry)

            // Performance metrics
            Timer.builder("apex.transfer.processing_time")
                .description("Time to process transfer end-to-end")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(registry)

            // Error metrics
            Counter.builder("apex.transfer.failures")
                .description("Number of failed transfers")
                .tag("type", "business_error")
                .register(registry)
        }
    }

    @Bean
    fun tracingConfiguration(): TracingConfiguration {
        return TracingConfiguration.builder()
            .sampler(Sampler.ALWAYS_SAMPLE)
            .propagator(W3CPropagator.getInstance())
            .exporter(JaegerExporter.builder()
                .endpoint("http://jaeger-collector:14250")
                .build())
            .build()
    }
}

// Custom health indicators
@Component
class LiquidityHealthIndicator : HealthIndicator {

    override fun health(): Health {
        val usdBalance = liquidityService.getPoolBalance(Currency.USD)
        val cadBalance = liquidityService.getPoolBalance(Currency.CAD)

        val usdUtilization = liquidityService.getUtilization(Currency.USD)
        val cadUtilization = liquidityService.getUtilization(Currency.CAD)

        return when {
            usdUtilization > 90 || cadUtilization > 90 -> {
                Health.down()
                    .withDetail("reason", "Critical liquidity levels")
                    .withDetail("usd_utilization", "$usdUtilization%")
                    .withDetail("cad_utilization", "$cadUtilization%")
                    .build()
            }
            usdUtilization > 70 || cadUtilization > 70 -> {
                Health.status("WARNING")
                    .withDetail("reason", "High liquidity utilization")
                    .withDetail("usd_utilization", "$usdUtilization%")
                    .withDetail("cad_utilization", "$cadUtilization%")
                    .build()
            }
            else -> {
                Health.up()
                    .withDetail("usd_balance", usdBalance)
                    .withDetail("cad_balance", cadBalance)
                    .build()
            }
        }
    }
}

// Alert configuration
@Service
class AlertingService {

    fun sendAlert(alert: Alert) {
        when (alert.severity) {
            Severity.CRITICAL -> {
                // Page on-call immediately
                pagerDutyClient.createIncident(
                    title = alert.title,
                    description = alert.description,
                    urgency = "high",
                    escalationPolicy = "immediate"
                )

                // Send to Slack
                slackClient.sendMessage(
                    channel = "#apex-critical-alerts",
                    message = "🚨 CRITICAL: ${alert.title}\n${alert.description}"
                )

                // Email executives
                emailService.send(
                    to = listOf("cto@apex.com", "ceo@apex.com"),
                    subject = "CRITICAL ALERT: ${alert.title}",
                    body = alert.description
                )
            }

            Severity.HIGH -> {
                // Alert engineering team
                pagerDutyClient.createIncident(
                    title = alert.title,
                    description = alert.description,
                    urgency = "low"
                )

                slackClient.sendMessage(
                    channel = "#apex-alerts",
                    message = "⚠️ HIGH: ${alert.title}\n${alert.description}"
                )
            }

            Severity.MEDIUM -> {
                // Log and notify
                slackClient.sendMessage(
                    channel = "#apex-monitoring",
                    message = "ℹ️ ${alert.title}\n${alert.description}"
                )
            }

            Severity.LOW -> {
                // Just log
                logger.info("Alert: ${alert.title} - ${alert.description}")
            }
        }
    }
}
```

### 10.4 Disaster Recovery Implementation

```kotlin
// Disaster recovery orchestration
@Service
class DisasterRecoveryService {

    @Scheduled(fixedDelay = 30000) // Every 30 seconds
    fun monitorPrimaryRegion() {
        val primaryHealth = checkRegionHealth(Region.US_EAST_1)

        if (!primaryHealth.isHealthy) {
            handlePrimaryFailure(primaryHealth)
        }
    }

    private fun handlePrimaryFailure(health: RegionHealth) {
        if (health.consecutiveFailures >= 3) {
            initiateFailover()
        }
    }

    fun initiateFailover(): Either<DRError, FailoverResult> {
        return Either.fx {
            logger.critical("INITIATING DISASTER RECOVERY FAILOVER")

            // Step 1: Verify secondary is healthy
            val secondaryHealth = !checkSecondaryHealth()

            // Step 2: Promote secondary database
            !promoteSecondaryDatabase()

            // Step 3: Update DNS
            !updateDNSToSecondary()

            // Step 4: Activate secondary Kubernetes cluster
            !activateSecondaryCluster()

            // Step 5: Verify services are running
            !verifySecondaryServices()

            // Step 6: Update configuration
            !updateConfigurationForDR()

            // Step 7: Notify stakeholders
            notifyFailoverComplete()

            FailoverResult(
                startTime = Instant.now(),
                completionTime = Instant.now(),
                rto = Duration.between(startTime, completionTime),
                rpo = calculateDataLoss()
            )
        }
    }

    private fun promoteSecondaryDatabase(): Either<DRError, Unit> {
        // Promote RDS read replica to primary
        val promoteRequest = PromoteReadReplicaRequest()
            .withDBInstanceIdentifier("apex-ca-central-replica")
            .withBackupRetentionPeriod(7)

        return try {
            rdsClient.promoteReadReplica(promoteRequest)

            // Wait for promotion to complete
            waitForDatabasePromotion("apex-ca-central-replica")

            Either.Right(Unit)
        } catch (e: Exception) {
            Either.Left(DRError.DatabasePromotionFailed(e.message))
        }
    }

    private fun updateDNSToSecondary(): Either<DRError, Unit> {
        val changeRequest = ChangeResourceRecordSetsRequest()
            .withHostedZoneId(HOSTED_ZONE_ID)
            .withChangeBatch(ChangeBatch()
                .withChanges(
                    Change()
                        .withAction(ChangeAction.UPSERT)
                        .withResourceRecordSet(
                            ResourceRecordSet()
                                .withName("api.apex.com")
                                .withType(RRType.A)
                                .withAliasTarget(
                                    AliasTarget()
                                        .withHostedZoneId(CA_CENTRAL_ALB_ZONE)
                                        .withDNSName(CA_CENTRAL_ALB_DNS)
                                )
                        )
                )
            )

        return try {
            route53Client.changeResourceRecordSets(changeRequest)
            Either.Right(Unit)
        } catch (e: Exception) {
            Either.Left(DRError.DNSUpdateFailed(e.message))
        }
    }
}
```

---

## 11. Testing Strategy & Fake Bank Simulator

### 11.1 Comprehensive Testing Architecture

```mermaid
graph TD
    subgraph "Test Types"
        UT[Unit Tests]
        IT[Integration Tests]
        E2E[End-to-End Tests]
        PT[Performance Tests]
        CT[Chaos Tests]
        ST[Security Tests]
    end

    subgraph "Test Infrastructure"
        TC[TestContainers]
        FB[Fake Bank Simulator]
        MD[Mock Data Generator]
        LS[Load Simulator]
    end

    subgraph "Test Environments"
        LOCAL[Local Docker]
        CI[CI Pipeline]
        STAGING[Staging Env]
        SANDBOX[Partner Sandbox]
    end

    UT --> TC
    IT --> TC & FB
    E2E --> FB & MD
    PT --> LS & FB
    CT --> FB
    ST --> MD

    TC --> LOCAL & CI
    FB --> LOCAL & CI & STAGING & SANDBOX
```

### 11.2 Fake Bank Simulator Implementation

```kotlin
// Comprehensive fake bank simulator
@RestController
@RequestMapping("/fake-bank")
@Profile("test", "development", "sandbox")
class FakeBankSimulator {

    private val accounts = ConcurrentHashMap<String, FakeBankAccount>()
    private val pendingReturns = ConcurrentLinkedQueue<ScheduledReturn>()

    @PostConstruct
    fun initializeTestAccounts() {
        // US test accounts
        accounts["123456789"] = FakeBankAccount(
            accountNumber = "123456789",
            routingNumber = "110000000",
            balance = 1000000_00, // $1M
            behavior = AccountBehavior.NORMAL,
            country = Country.US
        )

        accounts["NSF_ACCOUNT"] = FakeBankAccount(
            accountNumber = "999999001",
            routingNumber = "110000000",
            balance = 100, // $1
            behavior = AccountBehavior.ALWAYS_NSF,
            country = Country.US
        )

        accounts["SLOW_ACCOUNT"] = FakeBankAccount(
            accountNumber = "999999002",
            routingNumber = "110000000",
            balance = 500000_00,
            behavior = AccountBehavior.SLOW_PROCESSING,
            country = Country.US
        )

        // Canadian test accounts
        accounts["CA_NORMAL"] = FakeBankAccount(
            accountNumber = "87654321",
            routingNumber = "00012345",
            balance = 1300000_00, // CAD $1.3M
            behavior = AccountBehavior.NORMAL,
            country = Country.CA
        )

        accounts["CA_RETURNS"] = FakeBankAccount(
            accountNumber = "999999003",
            routingNumber = "00012345",
            balance = 100000_00,
            behavior = AccountBehavior.RANDOM_RETURNS,
            returnProbability = 0.3,
            country = Country.CA
        )
    }

    @PostMapping("/ach/debit")
    fun processACHDebit(@RequestBody request: ACHDebitRequest): ResponseEntity<BankResponse> {
        val account = accounts[request.accountNumber]
            ?: return ResponseEntity.badRequest().body(
                BankResponse(
                    status = "REJECTED",
                    code = "R03",
                    message = "No account/unable to locate account"
                )
            )

        return when (account.behavior) {
            AccountBehavior.NORMAL -> {
                if (account.balance >= request.amount) {
                    account.balance -= request.amount
                    ResponseEntity.ok(BankResponse(
                        status = "ACCEPTED",
                        transactionId = UUID.randomUUID().toString(),
                        message = "ACH debit accepted"
                    ))
                } else {
                    ResponseEntity.ok(BankResponse(
                        status = "REJECTED",
                        code = "R01",
                        message = "Insufficient funds"
                    ))
                }
            }

            AccountBehavior.ALWAYS_NSF -> {
                ResponseEntity.ok(BankResponse(
                    status = "REJECTED",
                    code = "R01",
                    message = "Insufficient funds"
                ))
            }

            AccountBehavior.SLOW_PROCESSING -> {
                Thread.sleep(5000) // Simulate slow processing
                ResponseEntity.ok(BankResponse(
                    status = "ACCEPTED",
                    transactionId = UUID.randomUUID().toString(),
                    message = "ACH debit accepted after delay"
                ))
            }

            AccountBehavior.RANDOM_RETURNS -> {
                val transactionId = UUID.randomUUID().toString()

                // Accept initially
                val response = BankResponse(
                    status = "ACCEPTED",
                    transactionId = transactionId,
                    message = "ACH debit accepted"
                )

                // Schedule return based on probability
                if (Random.nextDouble() < account.returnProbability) {
                    scheduleReturn(
                        transactionId = transactionId,
                        returnCode = randomReturnCode(),
                        delayHours = Random.nextInt(1, 48)
                    )
                }

                ResponseEntity.ok(response)
            }

            AccountBehavior.TIMEOUT -> {
                Thread.sleep(35000) // Trigger client timeout
                ResponseEntity.status(504).build()
            }
        }
    }

    @PostMapping("/fednow/payment")
    fun processFedNowPayment(@RequestBody request: FedNowRequest): ResponseEntity<BankResponse> {
        // Simulate FedNow instant processing
        val account = accounts[request.accountNumber]
            ?: return ResponseEntity.badRequest().body(
                BankResponse(
                    status = "REJECTED",
                    code = "AC03",
                    message = "Invalid creditor account number"
                )
            )

        return if (account.balance >= request.amount) {
            account.balance -= request.amount
            ResponseEntity.ok(BankResponse(
                status = "COMPLETED",
                transactionId = UUID.randomUUID().toString(),
                message = "FedNow payment completed instantly",
                settlementTime = Instant.now()
            ))
        } else {
            ResponseEntity.ok(BankResponse(
                status = "REJECTED",
                code = "AM04",
                message = "Insufficient funds"
            ))
        }
    }

    @PostMapping("/webhooks/returns/trigger")
    fun triggerReturn(@RequestBody request: TriggerReturnRequest): ResponseEntity<Void> {
        // Allow tests to trigger specific return scenarios
        val webhook = ReturnWebhook(
            originalTransactionId = request.transactionId,
            returnCode = request.returnCode,
            returnReason = getReturnReason(request.returnCode),
            amount = request.amount,
            effectiveDate = Instant.now()
        )

        // Send webhook to APEX
        webClient.post()
            .uri("${apexBaseUrl}/webhooks/bank/returns")
            .bodyValue(webhook)
            .retrieve()
            .toBodilessEntity()
            .block()

        return ResponseEntity.ok().build()
    }

    // Background return processor
    @Scheduled(fixedDelay = 10000) // Every 10 seconds
    fun processScheduledReturns() {
        val now = Instant.now()

        pendingReturns.removeIf { scheduledReturn ->
            if (scheduledReturn.scheduledTime.isBefore(now)) {
                sendReturnWebhook(scheduledReturn)
                true
            } else {
                false
            }
        }
    }

    private fun randomReturnCode(): String {
        val codes = listOf(
            "R01", // Insufficient funds
            "R02", // Account closed
            "R03", // No account
            "R04", // Invalid account number
            "R06", // Returned per ODFI request
            "R07", // Authorization revoked
            "R08", // Payment stopped
            "R09", // Uncollected funds
            "R10"  // Customer advises not authorized
        )
        return codes.random()
    }
}

enum class AccountBehavior {
    NORMAL,
    ALWAYS_NSF,
    SLOW_PROCESSING,
    RANDOM_RETURNS,
    TIMEOUT
}

data class FakeBankAccount(
    val accountNumber: String,
    val routingNumber: String,
    var balance: Long,
    val behavior: AccountBehavior,
    val returnProbability: Double = 0.0,
    val country: Country
)
```

### 11.3 Integration Testing Framework

```kotlin
// Comprehensive integration test suite
@SpringBootTest
@Testcontainers
@TestPropertySource(properties = ["spring.profiles.active=test"])
class PaymentRailIntegrationTest {

    companion object {
        @Container
        val postgres = PostgreSQLContainer("postgres:15")
            .withDatabaseName("apex_test")

        @Container
        val redis = GenericContainer("redis:7-alpine")
            .withExposedPorts(6379)

        @Container
        val kafka = KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:latest"))
    }

    @Test
    fun `should process USD to CAD transfer end-to-end`() {
        // Arrange
        val client = createTestClient("test_fintech")
        val quote = createQuote("USD", "CAD", 1000_00)

        // Act
        val transfer = webTestClient.post()
            .uri("/api/v1/transfers")
            .header("Authorization", "Bearer ${client.token}")
            .bodyValue(CreateTransferRequest(
                quoteId = quote.id,
                source = TestAccounts.USD_PLATFORM_BALANCE,
                destination = TestAccounts.CAD_BANK_ACCOUNT,
                reference = "TEST-001"
            ))
            .exchange()
            .expectStatus().isCreated
            .expectBody<Transfer>()
            .returnResult()
            .responseBody!!

        // Assert
        assertThat(transfer.status).isEqualTo(TransferStatus.POSTED)
        assertThat(transfer.sourceAmountCents).isEqualTo(1000_00)
        assertThat(transfer.destinationAmountCents).isGreaterThan(1300_00) // CAD amount

        // Verify ledger entries
        val entries = ledgerRepository.findByTransferId(transfer.id)
        assertThat(entries).hasSize(4) // Debit, Credit, FX P&L, Fee
        assertThat(entries.sumOf { it.debitAmount }).isEqualTo(entries.sumOf { it.creditAmount })

        // Verify webhook sent
        await().atMost(5, SECONDS).untilAsserted {
            val webhooks = webhookRepository.findByTransferId(transfer.id)
            assertThat(webhooks).hasSize(1)
            assertThat(webhooks[0].eventType).isEqualTo("transfer.posted")
        }
    }

    @Test
    fun `should handle concurrent transfers without race conditions`() {
        val numberOfTransfers = 100
        val latch = CountDownLatch(numberOfTransfers)
        val errors = ConcurrentLinkedQueue<Throwable>()
        val successes = AtomicInteger(0)

        // Create concurrent transfers
        repeat(numberOfTransfers) { i ->
            thread {
                try {
                    val transfer = createTransfer(
                        amount = 100_00,
                        reference = "CONCURRENT-$i"
                    )

                    if (transfer.status == TransferStatus.POSTED) {
                        successes.incrementAndGet()
                    }
                } catch (e: Exception) {
                    errors.add(e)
                } finally {
                    latch.countDown()
                }
            }
        }

        // Wait for all transfers to complete
        latch.await(30, SECONDS)

        // Verify results
        assertThat(errors).isEmpty()
        assertThat(successes.get()).isEqualTo(numberOfTransfers)

        // Verify ledger consistency
        val totalDebits = ledgerRepository.sumDebits()
        val totalCredits = ledgerRepository.sumCredits()
        assertThat(totalDebits).isEqualTo(totalCredits)
    }

    @Test
    fun `should handle bank failures gracefully`() {
        // Configure fake bank to fail
        fakeBankSimulator.setAccountBehavior("999999001", AccountBehavior.ALWAYS_NSF)

        val transfer = createTransfer(
            destination = BankAccount(
                routing = "110000000",
                account = "999999001",
                name = "Test Account"
            )
        )

        // Transfer should be posted internally but settlement should fail
        assertThat(transfer.status).isEqualTo(TransferStatus.POSTED)

        // Wait for settlement attempt
        await().atMost(10, SECONDS).untilAsserted {
            val settlement = settlementRepository.findByTransferId(transfer.id)
            assertThat(settlement?.status).isEqualTo(SettlementStatus.FAILED)
            assertThat(settlement?.errorCode).isEqualTo("R01")
        }

        // Verify compensation
        val finalTransfer = transferRepository.findById(transfer.id)
        assertThat(finalTransfer?.status).isEqualTo(TransferStatus.FAILED)

        // Verify ledger reversal
        val reversalEntries = ledgerRepository.findReversalsByTransferId(transfer.id)
        assertThat(reversalEntries).isNotEmpty()
    }
}
```

### 11.4 Performance Testing

```kotlin
// Load testing with Gatling integration
class ApexLoadTest : Simulation() {

    val httpProtocol = http
        .baseUrl("https://api.apex.com")
        .acceptHeader("application/json")
        .header("Authorization", "Bearer ${System.getenv("LOAD_TEST_TOKEN")}")

    // Test scenarios
    val createQuoteScenario = scenario("Create Quote")
        .exec(
            http("create_quote")
                .post("/api/v1/quotes")
                .body(StringBody("""{
                    "fromCurrency": "USD",
                    "toCurrency": "CAD",
                    "amount": "1000.00"
                }""")).asJson
                .check(status.is(201))
                .check(jsonPath("$.id").saveAs("quoteId"))
        )

    val createTransferScenario = scenario("Create Transfer")
        .exec(createQuoteScenario)
        .exec(
            http("create_transfer")
                .post("/api/v1/transfers")
                .body(StringBody("""{
                    "quoteId": "${quoteId}",
                    "source": {
                        "type": "platform_balance",
                        "accountId": "test_account"
                    },
                    "destination": {
                        "type": "bank_account",
                        "routing": "00012345",
                        "account": "67890123",
                        "name": "Test User"
                    }
                }""")).asJson
                .check(status.is(201))
        )

    // Load profiles
    setUp(
        // Baseline load
        createQuoteScenario.inject(
            constantUsersPerSec(10) during (5 minutes)
        ),

        // Transfer load
        createTransferScenario.inject(
            rampUsersPerSec(1) to 50 during (2 minutes),
            constantUsersPerSec(50) during (10 minutes),
            rampUsersPerSec(50) to 100 during (2 minutes),
            constantUsersPerSec(100) during (5 minutes)
        ),

        // Spike test
        createTransferScenario.inject(
            nothingFor(5 minutes),
            atOnceUsers(500),
            nothingFor(2 minutes),
            atOnceUsers(1000)
        )
    ).protocols(httpProtocol)
        .assertions(
            global.responseTime.max.lt(2000),
            global.responseTime.percentile(95).lt(500),
            global.successfulRequests.percent.gt(99),
            forAll.failedRequests.count.lt(100)
        )
}
```

---

## 12. SDK Architecture & Developer Experience

### 12.1 Multi-Language SDK Strategy

```mermaid
graph TD
    subgraph "SDK Generation Pipeline"
        SPEC[OpenAPI 3.0 Spec]
        GEN[Code Generator]
        TMPL[Language Templates]
        TEST[Automated Tests]
        PUB[Package Publishing]
    end

    subgraph "Supported SDKs"
        JS[JavaScript/TypeScript<br/>npm package]
        PY[Python<br/>pip package]
        JAVA[Java<br/>Maven package]
        GO[Go<br/>Go module]
        PHP[PHP<br/>Composer package]
        NET[.NET<br/>NuGet package]
        RUBY[Ruby<br/>Gem]
    end

    SPEC --> GEN
    TMPL --> GEN
    GEN --> JS & PY & JAVA & GO & PHP & NET & RUBY
    JS & PY & JAVA & GO & PHP & NET & RUBY --> TEST
    TEST --> PUB
```

### 12.2 TypeScript/JavaScript SDK

```typescript
// APEX TypeScript SDK
export class ApexClient {
    private readonly config: ApexConfig;
    private readonly http: AxiosInstance;
    private readonly webhooks: WebhookHandler;

    constructor(config: ApexConfig) {
        this.config = config;
        this.http = this.createHttpClient();
        this.webhooks = new WebhookHandler(config.webhookSecret);
    }

    private createHttpClient(): AxiosInstance {
        const client = axios.create({
            baseURL: this.config.environment === 'production'
                ? 'https://api.apex.com/v1'
                : 'https://api.sandbox.apex.com/v1',
            timeout: this.config.timeout || 30000,
            headers: {
                'User-Agent': `apex-node/${VERSION}`,
                'X-API-Version': '2024-01-01'
            }
        });

        // Add authentication
        client.interceptors.request.use((config) => {
            if (this.config.apiKey) {
                config.headers['X-API-Key'] = this.config.apiKey;
            } else if (this.config.oauth) {
                config.headers['Authorization'] = `Bearer ${this.config.oauth.accessToken}`;
            }
            return config;
        });

        // Add retry logic
        client.interceptors.response.use(
            response => response,
            async error => {
                if (this.shouldRetry(error) && error.config.__retryCount < 3) {
                    error.config.__retryCount = (error.config.__retryCount || 0) + 1;
                    const delay = Math.pow(2, error.config.__retryCount) * 1000;
                    await this.sleep(delay);
                    return client(error.config);
                }
                return Promise.reject(error);
            }
        );

        return client;
    }

    // Core methods
    async createQuote(params: QuoteParams): Promise<Quote> {
        const response = await this.http.post<Quote>('/quotes', {
            from_currency: params.fromCurrency,
            to_currency: params.toCurrency,
            amount: params.amount.toString(),
            amount_type: params.amountType || 'source'
        });
        return response.data;
    }

    async createTransfer(params: TransferParams): Promise<Transfer> {
        const idempotencyKey = params.idempotencyKey || uuidv4();

        const response = await this.http.post<Transfer>('/transfers', {
            quote_id: params.quoteId,
            source: params.source,
            destination: params.destination,
            reference: params.reference,
            metadata: params.metadata
        }, {
            headers: {
                'Idempotency-Key': idempotencyKey
            }
        });

        return response.data;
    }

    async getTransfer(transferId: string): Promise<Transfer> {
        const response = await this.http.get<Transfer>(`/transfers/${transferId}`);
        return response.data;
    }

    async listTransfers(params?: ListTransfersParams): Promise<TransferList> {
        const response = await this.http.get<TransferList>('/transfers', {
            params: {
                limit: params?.limit || 100,
                starting_after: params?.startingAfter,
                ending_before: params?.endingBefore,
                status: params?.status,
                created: params?.created
            }
        });
        return response.data;
    }

    // Webhook verification
    verifyWebhook(payload: string, signature: string, timestamp: number): boolean {
        return this.webhooks.verify(payload, signature, timestamp);
    }

    // Batch operations
    async createBatch(transfers: BatchTransferParams[]): Promise<BatchResult> {
        const response = await this.http.post<BatchResult>('/batch/transfers', {
            transfers: transfers
        });
        return response.data;
    }

    async getBatchStatus(batchId: string): Promise<BatchStatus> {
        const response = await this.http.get<BatchStatus>(`/batch/${batchId}`);
        return response.data;
    }

    // Platform-specific methods
    async getBalance(currency: Currency): Promise<Balance> {
        const response = await this.http.get<Balance>(`/balances/${currency}`);
        return response.data;
    }

    async registerWebhook(url: string, events: string[]): Promise<Webhook> {
        const response = await this.http.post<Webhook>('/webhooks/endpoints', {
            url: url,
            enabled_events: events
        });
        return response.data;
    }
}

// Type definitions
export interface ApexConfig {
    environment: 'production' | 'sandbox';
    apiKey?: string;
    oauth?: {
        clientId: string;
        clientSecret: string;
        accessToken?: string;
    };
    webhookSecret?: string;
    timeout?: number;
    retryConfig?: RetryConfig;
}

export interface Quote {
    id: string;
    from_currency: Currency;
    to_currency: Currency;
    source_amount: string;
    destination_amount: string;
    rate: string;
    fee: string;
    expires_at: string;
    created_at: string;
}

export interface Transfer {
    id: string;
    status: TransferStatus;
    source_amount: string;
    source_currency: Currency;
    destination_amount: string;
    destination_currency: Currency;
    fee: string;
    reference?: string;
    metadata?: Record<string, any>;
    created_at: string;
    completed_at?: string;
    error?: TransferError;
}

export type Currency = 'USD' | 'CAD' | 'EUR' | 'GBP';
export type TransferStatus = 'created' | 'processing' | 'completed' | 'failed';

// Usage example
const apex = new ApexClient({
    environment: 'production',
    apiKey: process.env.APEX_API_KEY
});

// Create a transfer
const quote = await apex.createQuote({
    fromCurrency: 'USD',
    toCurrency: 'CAD',
    amount: 1000.00
});

const transfer = await apex.createTransfer({
    quoteId: quote.id,
    source: {
        type: 'platform_balance',
        account_id: 'acct_123'
    },
    destination: {
        type: 'bank_account',
        routing: '00012345',
        account: '67890123',
        name: 'John Doe'
    },
    reference: 'PAYROLL-2024-01'
});
```

### 12.3 Python SDK

```python
# APEX Python SDK
from typing import Optional, Dict, Any, List
from datetime import datetime
from decimal import Decimal
import requests
from requests.adapters import HTTPAdapter
from urllib3.util.retry import Retry
import hmac
import hashlib
import json

class ApexClient:
    """APEX Payment Rail Python SDK"""

    def __init__(
        self,
        api_key: Optional[str] = None,
        environment: str = "production",
        timeout: int = 30,
        max_retries: int = 3
    ):
        self.api_key = api_key
        self.environment = environment
        self.timeout = timeout

        # Set base URL
        self.base_url = (
            "https://api.apex.com/v1"
            if environment == "production"
            else "https://api.sandbox.apex.com/v1"
        )

        # Configure session with retry
        self.session = requests.Session()
        retry_strategy = Retry(
            total=max_retries,
            backoff_factor=1,
            status_forcelist=[429, 500, 502, 503, 504],
        )
        adapter = HTTPAdapter(max_retries=retry_strategy)
        self.session.mount("https://", adapter)

        # Set default headers
        self.session.headers.update({
            "User-Agent": f"apex-python/{self.__version__}",
            "Content-Type": "application/json",
            "X-API-Version": "2024-01-01"
        })

        if api_key:
            self.session.headers["X-API-Key"] = api_key

    def create_quote(
        self,
        from_currency: str,
        to_currency: str,
        amount: Decimal,
        amount_type: str = "source"
    ) -> Dict[str, Any]:
        """Create a currency exchange quote"""

        payload = {
            "from_currency": from_currency,
            "to_currency": to_currency,
            "amount": str(amount),
            "amount_type": amount_type
        }

        response = self.session.post(
            f"{self.base_url}/quotes",
            json=payload,
            timeout=self.timeout
        )
        response.raise_for_status()
        return response.json()

    def create_transfer(
        self,
        quote_id: Optional[str] = None,
        source: Dict[str, Any] = None,
        destination: Dict[str, Any] = None,
        amount: Optional[Decimal] = None,
        currency: Optional[str] = None,
        reference: Optional[str] = None,
        metadata: Optional[Dict[str, Any]] = None,
        idempotency_key: Optional[str] = None
    ) -> Dict[str, Any]:
        """Create a new transfer"""

        payload = {
            "quote_id": quote_id,
            "source": source,
            "destination": destination,
            "reference": reference,
            "metadata": metadata or {}
        }

        if amount and currency:
            payload["amount"] = str(amount)
            payload["currency"] = currency

        headers = {}
        if idempotency_key:
            headers["Idempotency-Key"] = idempotency_key

        response = self.session.post(
            f"{self.base_url}/transfers",
            json=payload,
            headers=headers,
            timeout=self.timeout
        )
        response.raise_for_status()
        return response.json()

    def get_transfer(self, transfer_id: str) -> Dict[str, Any]:
        """Get transfer details"""

        response = self.session.get(
            f"{self.base_url}/transfers/{transfer_id}",
            timeout=self.timeout
        )
        response.raise_for_status()
        return response.json()

    def list_transfers(
        self,
        limit: int = 100,
        starting_after: Optional[str] = None,
        ending_before: Optional[str] = None,
        status: Optional[str] = None,
        created: Optional[Dict[str, Any]] = None
    ) -> Dict[str, Any]:
        """List transfers with pagination"""

        params = {
            "limit": limit
        }

        if starting_after:
            params["starting_after"] = starting_after
        if ending_before:
            params["ending_before"] = ending_before
        if status:
            params["status"] = status
        if created:
            params["created"] = created

        response = self.session.get(
            f"{self.base_url}/transfers",
            params=params,
            timeout=self.timeout
        )
        response.raise_for_status()
        return response.json()

    def verify_webhook(
        self,
        payload: str,
        signature: str,
        timestamp: int,
        secret: str
    ) -> bool:
        """Verify webhook signature"""

        signed_payload = f"{timestamp}.{payload}"
        expected_signature = hmac.new(
            secret.encode(),
            signed_payload.encode(),
            hashlib.sha256
        ).hexdigest()

        return hmac.compare_digest(
            f"sha256={expected_signature}",
            signature
        )

    def create_batch(
        self,
        transfers: List[Dict[str, Any]]
    ) -> Dict[str, Any]:
        """Create batch transfer"""

        payload = {
            "transfers": transfers
        }

        response = self.session.post(
            f"{self.base_url}/batch/transfers",
            json=payload,
            timeout=self.timeout * 2  # Longer timeout for batch
        )
        response.raise_for_status()
        return response.json()

# Usage example
if __name__ == "__main__":
    # Initialize client
    client = ApexClient(
        api_key=os.environ.get("APEX_API_KEY"),
        environment="sandbox"
    )

    # Create quote
    quote = client.create_quote(
        from_currency="USD",
        to_currency="CAD",
        amount=Decimal("1000.00")
    )
    print(f"Quote: {quote['id']} - Rate: {quote['rate']}")

    # Create transfer
    transfer = client.create_transfer(
        quote_id=quote["id"],
        source={
            "type": "platform_balance",
            "account_id": "acct_123"
        },
        destination={
            "type": "bank_account",
            "routing": "00012345",
            "account": "67890123",
            "name": "John Doe"
        },
        reference="PAYMENT-001"
    )
    print(f"Transfer: {transfer['id']} - Status: {transfer['status']}")
```

---

## 13. MVP Implementation Roadmap

### 13.1 Phase 1: MVP Core (Months 0-3)

```mermaid
gantt
    title MVP Implementation Timeline
    dateFormat  YYYY-MM-DD
    section Infrastructure
    AWS Setup           :a1, 2024-01-01, 14d
    Kubernetes Config   :a2, after a1, 7d
    Database Setup      :a3, after a1, 7d

    section Core Services
    Payment Orchestrator :b1, 2024-01-15, 21d
    Ledger Service      :b2, 2024-01-15, 21d
    Treasury Service    :b3, after b1, 14d
    FX Service          :b4, after b1, 14d

    section Bank Integration
    ACH Connector       :c1, 2024-02-01, 14d
    EFT Connector       :c2, 2024-02-01, 14d
    Fake Bank Simulator :c3, 2024-01-20, 7d

    section API & Security
    API Gateway         :d1, 2024-02-15, 7d
    Authentication      :d2, after d1, 7d
    Basic Compliance    :d3, after d2, 14d

    section Testing
    Integration Tests   :e1, 2024-02-20, 14d
    Load Testing        :e2, after e1, 7d
    Security Audit      :e3, after e2, 7d

    section Launch Prep
    Pilot Partners      :f1, 2024-03-01, 14d
    Production Deploy   :f2, after f1, 7d
    Go Live             :milestone, after f2, 0d
```

### 13.2 MVP Feature Set

```yaml
# MVP Core Features (Month 1-3)
mvp_features:
  transfers:
    - USD to CAD instant transfers
    - CAD to USD instant transfers
    - Single transfer API
    - Transfer status tracking

  settlement:
    - ACH debit/credit (US)
    - EFT debit/credit (Canada)
    - Same-day ACH support
    - Basic return handling

  liquidity:
    - Pre-funded pools ($5M USD, $6.5M CAD)
    - Manual rebalancing
    - Basic monitoring

  compliance:
    - Basic KYB for institutions
    - OFAC sanctions screening
    - Transaction limits
    - Manual review queue

  integration:
    - REST API
    - API key authentication
    - Basic webhooks
    - JavaScript SDK

  operations:
    - Basic monitoring (Prometheus)
    - Manual deployment
    - Daily reconciliation
    - Email alerts

# Phase 2 Enhancements (Month 4-6)
phase2_features:
  transfers:
    - Batch transfers
    - Scheduled transfers
    - Multi-currency quotes

  settlement:
    - FedNow integration
    - Interac e-Transfer
    - Automated returns

  liquidity:
    - Automated rebalancing
    - Predictive analytics
    - Multi-pool management

  compliance:
    - Real-time AML monitoring
    - Automated SAR filing
    - Risk scoring

  integration:
    - OAuth2 authentication
    - Certificate-based auth
    - Python, Java SDKs
    - ISO 20022 support

  operations:
    - Auto-scaling
    - Blue-green deployment
    - Real-time reconciliation
    - PagerDuty integration
```

### 13.3 MVP Success Metrics

```yaml
technical_metrics:
  performance:
    api_latency_p95: "< 400ms"
    transfer_processing: "< 10 seconds"
    system_uptime: "> 99.9%"

  scale:
    daily_transfers: "> 1,000"
    peak_tps: "> 50"
    total_volume: "> $10M/month"

  quality:
    error_rate: "< 0.1%"
    failed_transfers: "< 0.05%"
    false_positive_compliance: "< 5%"

business_metrics:
  customers:
    pilot_partners: 5
    active_integrations: 3
    monthly_active_users: 100

  volume:
    monthly_transfers: 10000
    monthly_volume: "$10M"
    average_ticket: "$1000"

  revenue:
    monthly_revenue: "$25,000"
    gross_margin: "> 80%"
    customer_acquisition_cost: "< $5000"
```

---

## 14. Advanced Features & ML Implementation

### 14.1 Machine Learning Risk Model

```python
# ML-based risk scoring system
import pandas as pd
import numpy as np
from sklearn.ensemble import RandomForestClassifier, IsolationForest
from sklearn.preprocessing import StandardScaler
import joblib
from typing import Dict, List, Tuple

class APEXRiskModel:
    """Machine learning model for transfer risk assessment"""

    def __init__(self):
        self.fraud_model = None
        self.anomaly_model = None
        self.feature_scaler = StandardScaler()
        self.feature_importance = {}

    def extract_features(self, transfer: Dict) -> np.ndarray:
        """Extract features from transfer for ML model"""

        features = []

        # Amount features
        features.append(np.log1p(transfer['amount_cents']))
        features.append(transfer['amount_cents'] > 10000_00)  # High value
        features.append(transfer['amount_cents'] < 100_00)    # Micro transaction

        # Time features
        hour = transfer['created_at'].hour
        features.append(hour)
        features.append(hour < 6 or hour > 22)  # Off hours
        features.append(transfer['created_at'].weekday() >= 5)  # Weekend

        # Velocity features
        features.append(transfer.get('daily_transfer_count', 0))
        features.append(transfer.get('hourly_transfer_count', 0))
        features.append(transfer.get('daily_volume', 0))

        # Geographic features
        features.append(transfer['source_country'] != transfer['dest_country'])
        features.append(self.get_country_risk_score(transfer['dest_country']))

        # Historical features
        features.append(transfer.get('account_age_days', 0))
        features.append(transfer.get('previous_failures', 0))
        features.append(transfer.get('previous_returns', 0))

        # Pattern features
        features.append(transfer.get('unusual_amount', False))
        features.append(transfer.get('rapid_succession', False))
        features.append(transfer.get('round_amount', False))

        return np.array(features).reshape(1, -1)

    def train_fraud_model(self, training_data: pd.DataFrame):
        """Train fraud detection model"""

        X = training_data.drop(['is_fraud', 'transfer_id'], axis=1)
        y = training_data['is_fraud']

        # Scale features
        X_scaled = self.feature_scaler.fit_transform(X)

        # Train Random Forest
        self.fraud_model = RandomForestClassifier(
            n_estimators=100,
            max_depth=10,
            min_samples_split=20,
            class_weight='balanced',
            random_state=42
        )
        self.fraud_model.fit(X_scaled, y)

        # Train Isolation Forest for anomaly detection
        self.anomaly_model = IsolationForest(
            contamination=0.01,
            random_state=42
        )
        self.anomaly_model.fit(X_scaled[y == 0])  # Train on normal data

        # Calculate feature importance
        self.feature_importance = dict(zip(
            X.columns,
            self.fraud_model.feature_importances_
        ))

        # Save models
        self.save_models()

    def predict_risk(self, transfer: Dict) -> Dict:
        """Predict risk score for transfer"""

        features = self.extract_features(transfer)
        features_scaled = self.feature_scaler.transform(features)

        # Fraud probability
        fraud_prob = self.fraud_model.predict_proba(features_scaled)[0, 1]

        # Anomaly score
        anomaly_score = self.anomaly_model.decision_function(features_scaled)[0]
        is_anomaly = self.anomaly_model.predict(features_scaled)[0] == -1

        # Combined risk score (0-100)
        risk_score = min(100, int(
            fraud_prob * 60 +  # 60% weight to fraud probability
            (1 - (anomaly_score + 1) / 2) * 40  # 40% weight to anomaly
        ))

        # Get top risk factors
        feature_values = features[0]
        risk_factors = []
        for i, (feature, importance) in enumerate(
            sorted(self.feature_importance.items(),
                   key=lambda x: x[1],
                   reverse=True)[:5]
        ):
            if feature_values[i] > 0:
                risk_factors.append({
                    'factor': feature,
                    'value': feature_values[i],
                    'contribution': importance
                })

        return {
            'risk_score': risk_score,
            'fraud_probability': float(fraud_prob),
            'anomaly_score': float(anomaly_score),
            'is_anomaly': bool(is_anomaly),
            'risk_level': self.get_risk_level(risk_score),
            'risk_factors': risk_factors,
            'action': self.get_recommended_action(risk_score)
        }

    def get_risk_level(self, score: int) -> str:
        if score >= 80:
            return 'CRITICAL'
        elif score >= 60:
            return 'HIGH'
        elif score >= 40:
            return 'MEDIUM'
        elif score >= 20:
            return 'LOW'
        else:
            return 'MINIMAL'

    def get_recommended_action(self, score: int) -> str:
        if score >= 80:
            return 'BLOCK'
        elif score >= 60:
            return 'MANUAL_REVIEW'
        elif score >= 40:
            return 'ENHANCED_MONITORING'
        else:
            return 'APPROVE'

    def update_model(self, new_data: pd.DataFrame):
        """Incremental model update with new data"""

        # Combine with existing training data
        combined_data = pd.concat([self.training_data, new_data])

        # Retrain if significant new patterns
        if len(new_data) > 1000 or self.detect_drift(new_data):
            self.train_fraud_model(combined_data)
            self.training_data = combined_data

    def detect_drift(self, new_data: pd.DataFrame) -> bool:
        """Detect if model performance is degrading"""

        X_new = new_data.drop(['is_fraud', 'transfer_id'], axis=1)
        X_scaled = self.feature_scaler.transform(X_new)

        # Check prediction distribution
        predictions = self.fraud_model.predict_proba(X_scaled)[:, 1]

        # Compare with historical distribution
        historical_mean = 0.02  # 2% historical fraud rate
        current_mean = predictions.mean()

        # Significant drift if >20% change
        return abs(current_mean - historical_mean) / historical_mean > 0.2
```

### 14.2 Predictive Liquidity Management

```kotlin
// Advanced liquidity prediction system
@Service
class PredictiveLiquidityService {

    fun predictLiquidityDemand(): LiquidityForecast {
        val historicalData = getHistoricalData()
        val features = extractTemporalFeatures(historicalData)

        // Time series prediction using ARIMA
        val arimaModel = trainARIMAModel(historicalData)
        val baselinePrediction = arimaModel.forecast(periods = 168) // Next 7 days hourly

        // Adjust for known events
        val eventAdjustedPrediction = adjustForEvents(baselinePrediction)

        // Apply ML model for pattern recognition
        val mlAdjustment = mlModel.predictDemandAdjustment(features)

        val finalPrediction = combinePredictions(
            baseline = eventAdjustedPrediction,
            mlAdjustment = mlAdjustment
        )

        return LiquidityForecast(
            predictions = finalPrediction,
            confidence = calculateConfidenceIntervals(finalPrediction),
            recommendations = generateRecommendations(finalPrediction),
            alerts = identifyRisks(finalPrediction)
        )
    }

    private fun generateRecommendations(forecast: Map<Currency, List<PredictedDemand>>): List<Recommendation> {
        val recommendations = mutableListOf<Recommendation>()

        forecast.forEach { (currency, demands) ->
            val currentBalance = liquidityService.getBalance(currency)
            val peak24h = demands.take(24).maxOf { it.amount }
            val peak7d = demands.maxOf { it.amount }

            // Immediate rebalancing needed
            if (peak24h > currentBalance * 0.8) {
                recommendations.add(Recommendation(
                    priority = Priority.CRITICAL,
                    action = "IMMEDIATE_REBALANCE",
                    currency = currency,
                    amount = peak24h - currentBalance + bufferAmount(currency),
                    reason = "24-hour demand exceeds 80% of current balance"
                ))
            }

            // Proactive rebalancing
            if (peak7d > currentBalance * 1.5) {
                recommendations.add(Recommendation(
                    priority = Priority.HIGH,
                    action = "SCHEDULE_REBALANCE",
                    currency = currency,
                    amount = peak7d - currentBalance,
                    timing = findOptimalRebalanceTime(demands),
                    reason = "7-day peak exceeds current capacity"
                ))
            }

            // Optimization opportunity
            val averageDemand = demands.map { it.amount }.average()
            if (currentBalance > averageDemand * 5) {
                recommendations.add(Recommendation(
                    priority = Priority.LOW,
                    action = "REDUCE_POOL",
                    currency = currency,
                    amount = currentBalance - (averageDemand * 3),
                    reason = "Excess liquidity can be redeployed"
                ))
            }
        }

        return recommendations
    }
}
```

---

## 15. Appendices

### 15.1 Complete API Specification

```yaml
openapi: 3.0.3
info:
  title: APEX Payment Rail API
  version: 1.0.0
  description: Production-ready cross-border payment infrastructure API

servers:
  - url: https://api.apex.com/v1
    description: Production
  - url: https://api.sandbox.apex.com/v1
    description: Sandbox

paths:
  /quotes:
    post:
      summary: Create FX Quote
      operationId: createQuote
      tags: [Quotes]
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/QuoteRequest'
      responses:
        '201':
          description: Quote created
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/Quote'

  /transfers:
    post:
      summary: Create Transfer
      operationId: createTransfer
      tags: [Transfers]
      parameters:
        - name: Idempotency-Key
          in: header
          required: true
          schema:
            type: string
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/TransferRequest'
      responses:
        '201':
          description: Transfer created
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/Transfer'

  /transfers/{transferId}:
    get:
      summary: Get Transfer
      operationId: getTransfer
      tags: [Transfers]
      parameters:
        - name: transferId
          in: path
          required: true
          schema:
            type: string
      responses:
        '200':
          description: Transfer details
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/Transfer'

  /batch/transfers:
    post:
      summary: Create Batch Transfer
      operationId: createBatch
      tags: [Batch]
      requestBody:
        required: true
        content:
          application/json:
            schema:
              $ref: '#/components/schemas/BatchRequest'
      responses:
        '202':
          description: Batch accepted
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/BatchResponse'

components:
  schemas:
    QuoteRequest:
      type: object
      required: [from_currency, to_currency, amount]
      properties:
        from_currency:
          type: string
          enum: [USD, CAD]
        to_currency:
          type: string
          enum: [USD, CAD]
        amount:
          type: string
          pattern: '^\d+\.\d{2}$'
        amount_type:
          type: string
          enum: [source, destination]
          default: source

    Quote:
      type: object
      properties:
        id:
          type: string
        from_currency:
          type: string
        to_currency:
          type: string
        source_amount:
          type: string
        destination_amount:
          type: string
        rate:
          type: string
        fee:
          type: string
        expires_at:
          type: string
          format: date-time

    TransferRequest:
      type: object
      required: [source, destination]
      properties:
        quote_id:
          type: string
        amount:
          type: string
        currency:
          type: string
        source:
          $ref: '#/components/schemas/Source'
        destination:
          $ref: '#/components/schemas/Destination'
        reference:
          type: string
        metadata:
          type: object

    Transfer:
      type: object
      properties:
        id:
          type: string
        status:
          type: string
          enum: [created, processing, posted, settling, completed, failed]
        source_amount:
          type: string
        source_currency:
          type: string
        destination_amount:
          type: string
        destination_currency:
          type: string
        fee:
          type: string
        reference:
          type: string
        created_at:
          type: string
          format: date-time
        completed_at:
          type: string
          format: date-time
        error:
          $ref: '#/components/schemas/Error'

  securitySchemes:
    ApiKey:
      type: apiKey
      in: header
      name: X-API-Key
    OAuth2:
      type: oauth2
      flows:
        clientCredentials:
          tokenUrl: /oauth/token
          scopes:
            transfers: Create and manage transfers
            read: Read transfer data
```

### 15.2 Configuration Templates

```yaml
# Production configuration template
production:
  database:
    host: ${DB_HOST}
    port: 5432
    name: apex_production
    username: ${DB_USER}
    password: ${DB_PASSWORD}
    pool:
      min: 10
      max: 50
      timeout: 30000

  redis:
    cluster:
      nodes:
        - ${REDIS_NODE_1}:6379
        - ${REDIS_NODE_2}:6379
        - ${REDIS_NODE_3}:6379
      password: ${REDIS_PASSWORD}

  liquidity:
    usd:
      min: 5000000_00  # $5M
      target: 10000000_00  # $10M
      max: 20000000_00  # $20M
    cad:
      min: 6500000_00  # CAD $6.5M
      target: 13000000_00  # CAD $13M
      max: 26000000_00  # CAD $26M

  compliance:
    sanctions_providers:
      - name: primary
        url: ${SANCTIONS_PRIMARY_URL}
        api_key: ${SANCTIONS_PRIMARY_KEY}
      - name: secondary
        url: ${SANCTIONS_SECONDARY_URL}
        api_key: ${SANCTIONS_SECONDARY_KEY}

  monitoring:
    prometheus:
      enabled: true
      port: 9090
    jaeger:
      enabled: true
      endpoint: ${JAEGER_ENDPOINT}
    alerts:
      pagerduty:
        service_key: ${PAGERDUTY_KEY}
      slack:
        webhook_url: ${SLACK_WEBHOOK}
```

### 15.3 Troubleshooting Guide

```markdown
## Common Issues & Solutions

### High Latency
**Symptoms**: API response time > 500ms
**Diagnosis**:
1. Check database connection pool: `SELECT count(*) FROM pg_stat_activity`
2. Check Redis memory: `redis-cli INFO memory`
3. Check service CPU/memory: `kubectl top pods`

**Solutions**:
1. Increase connection pool size
2. Add database read replicas
3. Scale horizontally: `kubectl scale deployment payment-orchestrator --replicas=10`

### Liquidity Depletion
**Symptoms**: INSUFFICIENT_LIQUIDITY errors
**Diagnosis**:
1. Check pool levels: `SELECT * FROM liquidity_pools`
2. Review recent volume: `SELECT sum(amount_cents) FROM transfers WHERE created_at > NOW() - INTERVAL '1 hour'`

**Solutions**:
1. Emergency rebalancing: `kubectl exec -it treasury-service -- ./rebalance.sh`
2. Increase pool thresholds
3. Activate credit facility

### Settlement Failures
**Symptoms**: Transfers stuck in SETTLING status
**Diagnosis**:
1. Check bank connector logs: `kubectl logs -f bank-connector`
2. Verify bank API status
3. Check return rates

**Solutions**:
1. Retry settlement: `UPDATE settlements SET status = 'pending' WHERE id = ?`
2. Switch to backup bank
3. Manual intervention required for persistent failures
```

---

## Final Summary

This comprehensive Technical Design Document provides a production-ready blueprint for building APEX Payment Rail - an infrastructure platform for instant cross-border payments between USD and CAD.

### Key Deliverables Covered:

1. **Complete Architecture** - All microservices, databases, and infrastructure components
2. **Detailed Implementation** - Production-ready code for all core services
3. **Integration Patterns** - Specific implementations for banks, fintechs, payroll, and marketplaces
4. **Security & Compliance** - Multi-layer security, KYB/AML, regulatory reporting
5. **Operations** - Monitoring, disaster recovery, deployment strategies
6. **Testing** - Comprehensive testing strategy with fake bank simulator
7. **SDK & Developer Experience** - Multi-language SDKs with examples
8. **MVP Roadmap** - 3-month implementation plan with clear milestones
9. **Advanced Features** - ML risk models, predictive analytics

### Ready for Implementation:

- **Immediate Start**: Infrastructure setup and core service development
- **Pilot Partners**: Ready to onboard 5 pilot institutions
- **Production Timeline**: 3 months to MVP, 6 months to full features
- **Scaling Path**: Architecture supports 10x growth without changes

This document serves as the definitive technical reference for building APEX from MVP through to becoming the dominant cross-border payment infrastructure platform.