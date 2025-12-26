package apex.compliance.domain

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "compliance_checks")
data class ComplianceCheck(
    @Id
    @Column(name = "id")
    val id: UUID = UUID.randomUUID(),

    @Column(name = "transfer_id", nullable = false)
    val transferId: UUID,

    @Column(name = "participant_id")
    val participantId: UUID? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "check_type", nullable = false)
    val checkType: CheckType,

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    var status: CheckStatus = CheckStatus.PENDING,

    @Enumerated(EnumType.STRING)
    @Column(name = "result")
    var result: CheckResult? = null,

    @Column(name = "risk_score")
    var riskScore: Int? = null,

    @Column(name = "risk_level")
    var riskLevel: String? = null,

    @Column(name = "flags")
    var flags: String? = null, // JSON array of flags

    @Column(name = "notes")
    var notes: String? = null,

    @Column(name = "reviewed_by")
    var reviewedBy: String? = null,

    @Column(name = "reviewed_at")
    var reviewedAt: Instant? = null,

    @Column(name = "expires_at")
    val expiresAt: Instant? = null,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)

enum class CheckType {
    SANCTIONS, AML, KYC, VELOCITY, AMOUNT_LIMIT, COUNTRY, PEP, FRAUD
}

enum class CheckStatus {
    PENDING, IN_PROGRESS, COMPLETED, FAILED, MANUAL_REVIEW
}

enum class CheckResult {
    PASS, FAIL, REVIEW_REQUIRED, INCONCLUSIVE
}

@Entity
@Table(name = "sanctions_entries")
data class SanctionsEntry(
    @Id
    @Column(name = "id")
    val id: UUID = UUID.randomUUID(),

    @Column(name = "name", nullable = false)
    val name: String,

    @Column(name = "name_normalized", nullable = false)
    val nameNormalized: String,

    @Column(name = "aliases")
    val aliases: String? = null, // JSON array

    @Enumerated(EnumType.STRING)
    @Column(name = "entity_type", nullable = false)
    val entityType: EntityType,

    @Column(name = "country_codes")
    val countryCodes: String? = null, // Comma-separated

    @Column(name = "list_name", nullable = false)
    val listName: String, // OFAC, UN, EU, etc.

    @Column(name = "list_id")
    val listId: String? = null,

    @Column(name = "active", nullable = false)
    var active: Boolean = true,

    @Column(name = "added_at", nullable = false)
    val addedAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now()
)

enum class EntityType {
    INDIVIDUAL, ORGANIZATION, VESSEL, AIRCRAFT
}

@Entity
@Table(name = "velocity_rules")
data class VelocityRule(
    @Id
    @Column(name = "id")
    val id: UUID = UUID.randomUUID(),

    @Column(name = "rule_name", unique = true, nullable = false)
    val ruleName: String,

    @Column(name = "description")
    val description: String? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false)
    val scope: VelocityScope,

    @Column(name = "time_window_minutes", nullable = false)
    val timeWindowMinutes: Int,

    @Column(name = "max_count")
    val maxCount: Int? = null,

    @Column(name = "max_amount_cents")
    val maxAmountCents: Long? = null,

    @Column(name = "currency")
    val currency: String? = null,

    @Column(name = "action", nullable = false)
    val action: String = "BLOCK", // BLOCK, REVIEW, ALERT

    @Column(name = "active", nullable = false)
    var active: Boolean = true,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant = Instant.now()
)

enum class VelocityScope {
    PARTICIPANT, ACCOUNT, IP_ADDRESS, DEVICE, GLOBAL
}

