package com.apex.orchestrator.domain.models

import jakarta.persistence.*
import java.time.Instant
import java.util.UUID

/**
 * Webhook subscription entity - stores customer webhook configurations
 */
@Entity
@Table(name = "webhook_subscriptions")
data class WebhookSubscription(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    val participantId: UUID,

    @Column(nullable = false)
    val url: String,

    @Column(nullable = false)
    val secret: String, // Used for HMAC signing

    @ElementCollection
    @CollectionTable(name = "webhook_events", joinColumns = [JoinColumn(name = "webhook_id")])
    @Column(name = "event_type")
    val events: List<String> = listOf(),

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: WebhookStatus = WebhookStatus.ACTIVE,

    @Column(nullable = false)
    var failureCount: Int = 0,

    var lastDeliveryAt: Instant? = null,

    var lastFailureAt: Instant? = null,

    var lastFailureReason: String? = null,

    @Column(nullable = false)
    val createdAt: Instant = Instant.now(),

    @Column(nullable = false)
    var updatedAt: Instant = Instant.now()
)

enum class WebhookStatus {
    ACTIVE,      // Normal operation
    PAUSED,      // Manually paused by user
    DISABLED,    // Disabled due to too many failures
    PENDING      // Awaiting verification
}

/**
 * Webhook delivery record - tracks each delivery attempt
 */
@Entity
@Table(name = "webhook_deliveries")
data class WebhookDelivery(
    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    val webhookId: UUID,

    @Column(nullable = false)
    val eventType: String,

    @Column(nullable = false)
    val transferId: UUID,

    @Column(columnDefinition = "TEXT", nullable = false)
    val payload: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: DeliveryStatus = DeliveryStatus.PENDING,

    @Column(nullable = false)
    var attemptCount: Int = 0,

    var responseCode: Int? = null,

    @Column(columnDefinition = "TEXT")
    var responseBody: String? = null,

    var deliveredAt: Instant? = null,

    var nextRetryAt: Instant? = null,

    @Column(columnDefinition = "TEXT")
    var lastError: String? = null,

    @Column(nullable = false)
    val createdAt: Instant = Instant.now(),

    @Column(nullable = false)
    var updatedAt: Instant = Instant.now()
)

enum class DeliveryStatus {
    PENDING,     // Waiting to be sent
    DELIVERED,   // Successfully delivered
    FAILED,      // Failed after all retries
    RETRYING     // Scheduled for retry
}

/**
 * Event types for webhooks
 */
object WebhookEventType {
    const val TRANSFER_CREATED = "transfer.created"
    const val TRANSFER_PROCESSING = "transfer.processing"
    const val TRANSFER_COMPLETED = "transfer.completed"
    const val TRANSFER_FAILED = "transfer.failed"
    const val TRANSFER_CANCELLED = "transfer.cancelled"
    const val COMPLIANCE_REVIEW_REQUIRED = "compliance.review_required"

    val ALL = listOf(
        TRANSFER_CREATED,
        TRANSFER_PROCESSING,
        TRANSFER_COMPLETED,
        TRANSFER_FAILED,
        TRANSFER_CANCELLED,
        COMPLIANCE_REVIEW_REQUIRED
    )
}

