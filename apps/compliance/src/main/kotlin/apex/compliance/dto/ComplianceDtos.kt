package apex.compliance.dto

import apex.compliance.domain.*
import com.fasterxml.jackson.annotation.JsonProperty
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class ComplianceCheckRequest(
    @field:NotNull(message = "Transfer ID is required")
    @JsonProperty("transfer_id")
    val transferId: UUID,

    @JsonProperty("participant_id")
    val participantId: UUID? = null,

    @JsonProperty("source_name")
    val sourceName: String? = null,

    @JsonProperty("source_country")
    val sourceCountry: String? = null,

    @JsonProperty("destination_name")
    val destinationName: String? = null,

    @JsonProperty("destination_country")
    val destinationCountry: String? = null,

    @field:NotNull(message = "Amount is required")
    @JsonProperty("amount_cents")
    val amountCents: Long,

    @field:NotBlank(message = "Currency is required")
    val currency: String,

    @JsonProperty("check_types")
    val checkTypes: List<CheckType>? = null, // If null, run all checks

    @JsonProperty("ip_address")
    val ipAddress: String? = null,

    @JsonProperty("device_id")
    val deviceId: String? = null
)

data class ComplianceCheckResponse(
    val id: UUID,
    @JsonProperty("transfer_id")
    val transferId: UUID,
    @JsonProperty("overall_status")
    val overallStatus: CheckStatus,
    @JsonProperty("overall_result")
    val overallResult: CheckResult?,
    @JsonProperty("risk_score")
    val riskScore: Int?,
    @JsonProperty("risk_level")
    val riskLevel: String?,
    val checks: List<IndividualCheckResponse>,
    val flags: List<String>,
    @JsonProperty("requires_manual_review")
    val requiresManualReview: Boolean,
    @JsonProperty("created_at")
    val createdAt: Instant,
    @JsonProperty("completed_at")
    val completedAt: Instant?
)

data class IndividualCheckResponse(
    val id: UUID,
    @JsonProperty("check_type")
    val checkType: CheckType,
    val status: CheckStatus,
    val result: CheckResult?,
    @JsonProperty("risk_score")
    val riskScore: Int?,
    val notes: String?,
    @JsonProperty("duration_ms")
    val durationMs: Long?
)

data class SanctionsScreenRequest(
    @field:NotBlank(message = "Name is required")
    val name: String,

    val country: String? = null,

    @JsonProperty("entity_type")
    val entityType: EntityType = EntityType.INDIVIDUAL,

    @JsonProperty("match_threshold")
    val matchThreshold: Int = 80 // Percentage match required
)

data class SanctionsScreenResponse(
    @JsonProperty("screened_name")
    val screenedName: String,
    @JsonProperty("is_match")
    val isMatch: Boolean,
    @JsonProperty("match_score")
    val matchScore: Int?,
    val matches: List<SanctionsMatchResponse>,
    @JsonProperty("lists_checked")
    val listsChecked: List<String>,
    @JsonProperty("screened_at")
    val screenedAt: Instant
)

data class SanctionsMatchResponse(
    val name: String,
    val aliases: List<String>,
    @JsonProperty("entity_type")
    val entityType: EntityType,
    @JsonProperty("list_name")
    val listName: String,
    val countries: List<String>,
    @JsonProperty("match_score")
    val matchScore: Int
)

data class VelocityCheckRequest(
    @field:NotNull(message = "Participant ID is required")
    @JsonProperty("participant_id")
    val participantId: UUID,

    @field:NotNull(message = "Amount is required")
    @JsonProperty("amount_cents")
    val amountCents: Long,

    @field:NotBlank(message = "Currency is required")
    val currency: String,

    @JsonProperty("ip_address")
    val ipAddress: String? = null,

    @JsonProperty("device_id")
    val deviceId: String? = null
)

data class VelocityCheckResponse(
    @JsonProperty("participant_id")
    val participantId: UUID,
    @JsonProperty("is_allowed")
    val isAllowed: Boolean,
    @JsonProperty("violations")
    val violations: List<VelocityViolation>,
    @JsonProperty("current_counts")
    val currentCounts: Map<String, VelocityCount>,
    @JsonProperty("checked_at")
    val checkedAt: Instant
)

data class VelocityViolation(
    @JsonProperty("rule_name")
    val ruleName: String,
    val scope: VelocityScope,
    val action: String,
    @JsonProperty("current_value")
    val currentValue: Long,
    @JsonProperty("limit_value")
    val limitValue: Long,
    @JsonProperty("time_window")
    val timeWindow: String
)

data class VelocityCount(
    val count: Int,
    @JsonProperty("amount_cents")
    val amountCents: Long,
    @JsonProperty("time_window")
    val timeWindow: String,
    @JsonProperty("window_start")
    val windowStart: Instant
)

data class ManualReviewRequest(
    @field:NotNull(message = "Check ID is required")
    @JsonProperty("check_id")
    val checkId: UUID,

    @field:NotNull(message = "Result is required")
    val result: CheckResult,

    @field:NotBlank(message = "Reviewer is required")
    val reviewer: String,

    val notes: String? = null
)

data class ManualReviewResponse(
    @JsonProperty("check_id")
    val checkId: UUID,
    @JsonProperty("transfer_id")
    val transferId: UUID,
    val result: CheckResult,
    val reviewer: String,
    @JsonProperty("reviewed_at")
    val reviewedAt: Instant
)

data class RiskAssessmentResponse(
    @JsonProperty("participant_id")
    val participantId: UUID,
    @JsonProperty("risk_score")
    val riskScore: Int,
    @JsonProperty("risk_level")
    val riskLevel: String, // LOW, MEDIUM, HIGH, CRITICAL
    val factors: List<RiskFactor>,
    @JsonProperty("last_assessment")
    val lastAssessment: Instant,
    @JsonProperty("next_review")
    val nextReview: Instant?
)

data class RiskFactor(
    val name: String,
    val weight: Int,
    val score: Int,
    val description: String
)

