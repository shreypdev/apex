package com.apex.orchestrator.domain.models

import jakarta.persistence.*
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "transfers")
data class Transfer(
    @Id
    @Column(name = "transfer_id")
    val transferId: UUID = UUID.randomUUID(),

    @Column(name = "participant_id", nullable = false)
    val participantId: UUID,

    @Column(name = "idempotency_key", unique = true)
    val idempotencyKey: String? = null,

    @Column(name = "source_currency", nullable = false)
    val sourceCurrency: String,

    @Column(name = "destination_currency", nullable = false)
    val destinationCurrency: String,

    @Column(name = "source_amount", nullable = false, precision = 19, scale = 4)
    val sourceAmount: BigDecimal,

    @Column(name = "destination_amount", precision = 19, scale = 4)
    val destinationAmount: BigDecimal? = null,

    @Column(name = "fx_rate", precision = 19, scale = 8)
    val fxRate: BigDecimal? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    var status: TransferStatus = TransferStatus.PENDING,

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false)
    val direction: TransferDirection,

    @Column(name = "reference", nullable = false)
    val reference: String,

    @Column(name = "description")
    val description: String? = null,

    @Embedded
    val sourceAccount: AccountDetails,

    @Embedded
    @AttributeOverrides(
        AttributeOverride(name = "accountNumber", column = Column(name = "dest_account_number")),
        AttributeOverride(name = "routingNumber", column = Column(name = "dest_routing_number")),
        AttributeOverride(name = "accountName", column = Column(name = "dest_account_name")),
        AttributeOverride(name = "bankName", column = Column(name = "dest_bank_name")),
        AttributeOverride(name = "accountType", column = Column(name = "dest_account_type"))
    )
    val destinationAccount: AccountDetails,

    @Column(name = "compliance_check_id")
    val complianceCheckId: UUID? = null,

    @Column(name = "ledger_transaction_id")
    val ledgerTransactionId: UUID? = null,

    @Column(name = "source_bank_reference")
    val sourceBankReference: String? = null,

    @Column(name = "destination_bank_reference")
    val destinationBankReference: String? = null,

    @Column(name = "webhook_url")
    val webhookUrl: String? = null,

    @Column(name = "failure_reason")
    var failureReason: String? = null,

    @Column(name = "metadata")
    val metadata: String? = null, // Stored as TEXT, contains JSON

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),

    @Column(name = "completed_at")
    var completedAt: Instant? = null,

    @OneToMany(mappedBy = "transfer", cascade = [CascadeType.ALL], fetch = FetchType.LAZY)
    val sagaSteps: MutableList<SagaStep> = mutableListOf()
)

@Embeddable
data class AccountDetails(
    @Column(name = "account_number", nullable = false)
    val accountNumber: String,

    @Column(name = "routing_number", nullable = false)
    val routingNumber: String,

    @Column(name = "account_name")
    val accountName: String? = null,

    @Column(name = "bank_name")
    val bankName: String? = null,

    @Column(name = "account_type")
    val accountType: String? = null
)

enum class TransferStatus {
    PENDING,
    VALIDATING,
    COMPLIANCE_CHECK,
    LIQUIDITY_CHECK,
    PROCESSING,
    SETTLING,
    COMPLETED,
    FAILED,
    CANCELLED,
    REVERSED
}

enum class TransferDirection {
    INBOUND,
    OUTBOUND,
    INTERNAL
}

@Entity
@Table(name = "saga_steps")
data class SagaStep(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transfer_id", nullable = false)
    val transfer: Transfer,

    @Column(name = "step_name", nullable = false)
    val stepName: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    var status: SagaStepStatus = SagaStepStatus.PENDING,

    @Column(name = "started_at")
    val startedAt: Instant = Instant.now(),

    @Column(name = "completed_at")
    var completedAt: Instant? = null,

    @Column(name = "error_message")
    var errorMessage: String? = null,

    @Column(name = "retry_count")
    var retryCount: Int = 0,

    @Column(name = "compensation_data")
    val compensationData: String? = null // Stored as TEXT, contains JSON
)

enum class SagaStepStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    FAILED,
    COMPENSATING,
    COMPENSATED
}