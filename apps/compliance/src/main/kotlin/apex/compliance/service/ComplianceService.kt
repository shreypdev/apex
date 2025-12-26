package apex.compliance.service

import apex.compliance.domain.*
import apex.compliance.dto.*
import apex.compliance.repository.*
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

@Service
class ComplianceService(
    private val checkRepository: ComplianceCheckRepository,
    private val sanctionsRepository: SanctionsEntryRepository,
    private val velocityRuleRepository: VelocityRuleRepository,
    private val redisTemplate: RedisTemplate<String, String>,
    private val objectMapper: ObjectMapper
) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    // Countries with enhanced due diligence requirements
    private val highRiskCountries = setOf("IR", "KP", "SY", "CU", "VE", "RU", "BY")
    
    // Amount thresholds
    private val reportingThresholdUsd = 10000_00L // $10,000
    private val enhancedReviewThresholdUsd = 50000_00L // $50,000

    @Transactional
    fun performComplianceCheck(request: ComplianceCheckRequest): ComplianceCheckResponse {
        logger.info("Starting compliance check for transfer ${request.transferId}")
        
        val startTime = System.currentTimeMillis()
        val checkTypes = request.checkTypes ?: CheckType.entries.toList()
        val checks = mutableListOf<ComplianceCheck>()
        val flags = mutableListOf<String>()
        var overallRiskScore = 0
        
        for (checkType in checkTypes) {
            val check = performIndividualCheck(request, checkType)
            checks.add(check)
            
            check.riskScore?.let { overallRiskScore += it }
            check.flags?.let { 
                flags.addAll(objectMapper.readValue(it, List::class.java) as List<String>)
            }
        }
        
        // Determine overall result
        val overallResult = determineOverallResult(checks)
        val overallStatus = if (checks.any { it.status == CheckStatus.MANUAL_REVIEW }) {
            CheckStatus.MANUAL_REVIEW
        } else if (checks.all { it.status == CheckStatus.COMPLETED }) {
            CheckStatus.COMPLETED
        } else {
            CheckStatus.IN_PROGRESS
        }
        
        val riskLevel = calculateRiskLevel(overallRiskScore)
        
        logger.info("Compliance check for ${request.transferId} completed: $overallResult (${System.currentTimeMillis() - startTime}ms)")
        
        return ComplianceCheckResponse(
            id = checks.first().id,
            transferId = request.transferId,
            overallStatus = overallStatus,
            overallResult = overallResult,
            riskScore = overallRiskScore,
            riskLevel = riskLevel,
            checks = checks.map { it.toResponse() },
            flags = flags.distinct(),
            requiresManualReview = overallStatus == CheckStatus.MANUAL_REVIEW,
            createdAt = checks.first().createdAt,
            completedAt = if (overallStatus == CheckStatus.COMPLETED) Instant.now() else null
        )
    }

    private fun performIndividualCheck(
        request: ComplianceCheckRequest,
        checkType: CheckType
    ): ComplianceCheck {
        val startTime = System.currentTimeMillis()
        
        val check = ComplianceCheck(
            transferId = request.transferId,
            participantId = request.participantId,
            checkType = checkType,
            status = CheckStatus.IN_PROGRESS
        )
        
        try {
            when (checkType) {
                CheckType.SANCTIONS -> runSanctionsCheck(check, request)
                CheckType.AML -> runAmlCheck(check, request)
                CheckType.VELOCITY -> runVelocityCheck(check, request)
                CheckType.AMOUNT_LIMIT -> runAmountLimitCheck(check, request)
                CheckType.COUNTRY -> runCountryCheck(check, request)
                CheckType.KYC -> runKycCheck(check, request)
                CheckType.PEP -> runPepCheck(check, request)
                CheckType.FRAUD -> runFraudCheck(check, request)
            }
            
            check.status = if (check.result == CheckResult.REVIEW_REQUIRED) {
                CheckStatus.MANUAL_REVIEW
            } else {
                CheckStatus.COMPLETED
            }
        } catch (e: Exception) {
            logger.error("Check failed for ${checkType}: ${e.message}", e)
            check.status = CheckStatus.FAILED
            check.result = CheckResult.INCONCLUSIVE
            check.notes = "Check failed: ${e.message}"
        }
        
        check.updatedAt = Instant.now()
        val saved = checkRepository.save(check)
        
        logger.debug("$checkType check completed in ${System.currentTimeMillis() - startTime}ms: ${check.result}")
        
        return saved
    }

    private fun runSanctionsCheck(check: ComplianceCheck, request: ComplianceCheckRequest) {
        val flags = mutableListOf<String>()
        var riskScore = 0
        
        // Screen source name
        request.sourceName?.let { name ->
            val matches = sanctionsRepository.searchByName(normalizeForSearch(name))
            if (matches.isNotEmpty()) {
                flags.add("SOURCE_SANCTIONS_MATCH")
                riskScore += 100
            }
        }
        
        // Screen destination name
        request.destinationName?.let { name ->
            val matches = sanctionsRepository.searchByName(normalizeForSearch(name))
            if (matches.isNotEmpty()) {
                flags.add("DESTINATION_SANCTIONS_MATCH")
                riskScore += 100
            }
        }
        
        check.result = if (riskScore > 0) CheckResult.REVIEW_REQUIRED else CheckResult.PASS
        check.riskScore = riskScore
        check.flags = objectMapper.writeValueAsString(flags)
    }

    private fun runAmlCheck(check: ComplianceCheck, request: ComplianceCheckRequest) {
        val flags = mutableListOf<String>()
        var riskScore = 0
        
        // Check for structuring patterns (just under reporting threshold)
        if (request.amountCents in (reportingThresholdUsd - 500_00L)..reportingThresholdUsd) {
            flags.add("POTENTIAL_STRUCTURING")
            riskScore += 30
        }
        
        // Large amount review
        if (request.amountCents >= enhancedReviewThresholdUsd) {
            flags.add("LARGE_AMOUNT_REVIEW")
            riskScore += 20
        }
        
        check.result = when {
            riskScore >= 50 -> CheckResult.REVIEW_REQUIRED
            riskScore > 0 -> CheckResult.PASS
            else -> CheckResult.PASS
        }
        check.riskScore = riskScore
        check.flags = objectMapper.writeValueAsString(flags)
    }

    private fun runVelocityCheck(check: ComplianceCheck, request: ComplianceCheckRequest) {
        val flags = mutableListOf<String>()
        var riskScore = 0
        
        request.participantId?.let { participantId ->
            val rules = velocityRuleRepository.findByActiveAndScope(true, VelocityScope.PARTICIPANT)
            
            for (rule in rules) {
                val key = "velocity:${rule.scope}:$participantId:${rule.ruleName}"
                val currentCount = redisTemplate.opsForValue().get(key)?.toLongOrNull() ?: 0L
                
                rule.maxCount?.let { maxCount ->
                    if (currentCount >= maxCount) {
                        flags.add("VELOCITY_${rule.ruleName.uppercase()}_EXCEEDED")
                        riskScore += 40
                    }
                }
            }
            
            // Increment velocity counter
            val windowKey = "velocity:participant:$participantId:daily"
            redisTemplate.opsForValue().increment(windowKey)
            redisTemplate.expire(windowKey, Duration.ofDays(1))
        }
        
        check.result = if (riskScore >= 40) CheckResult.FAIL else CheckResult.PASS
        check.riskScore = riskScore
        check.flags = objectMapper.writeValueAsString(flags)
    }

    private fun runAmountLimitCheck(check: ComplianceCheck, request: ComplianceCheckRequest) {
        val flags = mutableListOf<String>()
        var riskScore = 0
        
        // Check against daily limits
        val dailyLimit = 100000_00L // $100,000
        
        if (request.amountCents > dailyLimit) {
            flags.add("EXCEEDS_DAILY_LIMIT")
            check.result = CheckResult.FAIL
            riskScore += 50
        } else {
            check.result = CheckResult.PASS
        }
        
        check.riskScore = riskScore
        check.flags = objectMapper.writeValueAsString(flags)
    }

    private fun runCountryCheck(check: ComplianceCheck, request: ComplianceCheckRequest) {
        val flags = mutableListOf<String>()
        var riskScore = 0
        
        request.sourceCountry?.uppercase()?.let { country ->
            if (country in highRiskCountries) {
                flags.add("SOURCE_HIGH_RISK_COUNTRY")
                riskScore += 60
            }
        }
        
        request.destinationCountry?.uppercase()?.let { country ->
            if (country in highRiskCountries) {
                flags.add("DESTINATION_HIGH_RISK_COUNTRY")
                riskScore += 60
            }
        }
        
        check.result = when {
            riskScore >= 100 -> CheckResult.FAIL
            riskScore >= 50 -> CheckResult.REVIEW_REQUIRED
            else -> CheckResult.PASS
        }
        check.riskScore = riskScore
        check.flags = objectMapper.writeValueAsString(flags)
    }

    private fun runKycCheck(check: ComplianceCheck, request: ComplianceCheckRequest) {
        // In production, check KYC status from participant data
        check.result = CheckResult.PASS
        check.riskScore = 0
        check.flags = "[]"
    }

    private fun runPepCheck(check: ComplianceCheck, request: ComplianceCheckRequest) {
        // In production, check against PEP database
        check.result = CheckResult.PASS
        check.riskScore = 0
        check.flags = "[]"
    }

    private fun runFraudCheck(check: ComplianceCheck, request: ComplianceCheckRequest) {
        val flags = mutableListOf<String>()
        var riskScore = 0
        
        // Check IP and device patterns
        request.ipAddress?.let { ip ->
            // In production, check against fraud databases
            if (ip.startsWith("10.") || ip.startsWith("192.168.")) {
                // Internal IPs - low risk
            } else {
                // Track new IPs
                val ipKey = "fraud:ip:${request.participantId}:$ip"
                if (redisTemplate.opsForValue().get(ipKey) == null) {
                    redisTemplate.opsForValue().set(ipKey, "1", Duration.ofDays(30))
                    flags.add("NEW_IP_ADDRESS")
                    riskScore += 10
                }
            }
        }
        
        check.result = if (riskScore >= 30) CheckResult.REVIEW_REQUIRED else CheckResult.PASS
        check.riskScore = riskScore
        check.flags = objectMapper.writeValueAsString(flags)
    }

    fun screenSanctions(request: SanctionsScreenRequest): SanctionsScreenResponse {
        val normalizedName = normalizeForSearch(request.name)
        val matches = sanctionsRepository.searchByName(normalizedName)
        
        val matchResponses = matches.map { entry ->
            val score = calculateMatchScore(normalizedName, entry.nameNormalized)
            SanctionsMatchResponse(
                name = entry.name,
                aliases = entry.aliases?.let { 
                    objectMapper.readValue(it, List::class.java) as List<String> 
                } ?: emptyList(),
                entityType = entry.entityType,
                listName = entry.listName,
                countries = entry.countryCodes?.split(",") ?: emptyList(),
                matchScore = score
            )
        }.filter { it.matchScore >= request.matchThreshold }
        
        return SanctionsScreenResponse(
            screenedName = request.name,
            isMatch = matchResponses.isNotEmpty(),
            matchScore = matchResponses.maxOfOrNull { it.matchScore },
            matches = matchResponses,
            listsChecked = listOf("OFAC", "UN", "EU"),
            screenedAt = Instant.now()
        )
    }

    @Transactional
    fun submitManualReview(request: ManualReviewRequest): ManualReviewResponse {
        val check = checkRepository.findById(request.checkId)
            .orElseThrow { IllegalArgumentException("Check not found: ${request.checkId}") }
        
        check.result = request.result
        check.status = CheckStatus.COMPLETED
        check.reviewedBy = request.reviewer
        check.reviewedAt = Instant.now()
        check.notes = request.notes
        check.updatedAt = Instant.now()
        
        val saved = checkRepository.save(check)
        
        logger.info("Manual review completed for check ${request.checkId} by ${request.reviewer}: ${request.result}")
        
        return ManualReviewResponse(
            checkId = saved.id,
            transferId = saved.transferId,
            result = saved.result!!,
            reviewer = request.reviewer,
            reviewedAt = saved.reviewedAt!!
        )
    }

    fun getPendingReviews(): List<ComplianceCheckResponse> {
        val checks = checkRepository.findPendingReviews()
        
        return checks.groupBy { it.transferId }.map { (transferId, transferChecks) ->
            ComplianceCheckResponse(
                id = transferChecks.first().id,
                transferId = transferId,
                overallStatus = CheckStatus.MANUAL_REVIEW,
                overallResult = null,
                riskScore = transferChecks.sumOf { it.riskScore ?: 0 },
                riskLevel = null,
                checks = transferChecks.map { it.toResponse() },
                flags = emptyList(),
                requiresManualReview = true,
                createdAt = transferChecks.first().createdAt,
                completedAt = null
            )
        }
    }

    private fun determineOverallResult(checks: List<ComplianceCheck>): CheckResult? {
        return when {
            checks.any { it.result == CheckResult.FAIL } -> CheckResult.FAIL
            checks.any { it.result == CheckResult.REVIEW_REQUIRED } -> CheckResult.REVIEW_REQUIRED
            checks.any { it.result == CheckResult.INCONCLUSIVE } -> CheckResult.INCONCLUSIVE
            checks.all { it.result == CheckResult.PASS } -> CheckResult.PASS
            else -> null
        }
    }

    private fun calculateRiskLevel(score: Int): String = when {
        score >= 100 -> "CRITICAL"
        score >= 60 -> "HIGH"
        score >= 30 -> "MEDIUM"
        else -> "LOW"
    }

    private fun normalizeForSearch(name: String): String {
        return name.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun calculateMatchScore(query: String, target: String): Int {
        if (query == target) return 100
        if (target.contains(query) || query.contains(target)) return 90
        
        // Simple Levenshtein-based similarity
        val maxLen = maxOf(query.length, target.length)
        val distance = levenshteinDistance(query, target)
        return ((1 - distance.toDouble() / maxLen) * 100).toInt()
    }

    private fun levenshteinDistance(s1: String, s2: String): Int {
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }
        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j
        
        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + cost
                )
            }
        }
        return dp[s1.length][s2.length]
    }

    private fun ComplianceCheck.toResponse() = IndividualCheckResponse(
        id = id,
        checkType = checkType,
        status = status,
        result = result,
        riskScore = riskScore,
        notes = notes,
        durationMs = null
    )
}

