package com.apex.orchestrator.controller

import com.apex.orchestrator.domain.models.*
import com.apex.orchestrator.dto.*
import com.apex.orchestrator.service.ParticipantService
import com.apex.orchestrator.service.WebhookDeliveryService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.time.Instant
import java.util.UUID

@RestController
@RequestMapping("/api/v1/webhooks")
@Tag(name = "Webhooks", description = "Webhook management and delivery")
class WebhookController(
    private val webhookService: WebhookDeliveryService,
    private val participantService: ParticipantService
) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    @PostMapping
    @Operation(summary = "Register a new webhook", description = "Create a webhook subscription for transfer events")
    fun createWebhook(
        @RequestHeader("X-API-Key") apiKey: String,
        @Valid @RequestBody request: CreateWebhookRequest
    ): ResponseEntity<WebhookResponse> {
        val participant = participantService.validateApiKey(apiKey)
            ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()

        // Validate event types
        val invalidEvents = request.events.filter { it !in WebhookEventType.ALL }
        if (invalidEvents.isNotEmpty()) {
            return ResponseEntity.badRequest().body(
                WebhookResponse(
                    error = ErrorResponse(
                        code = "INVALID_EVENT_TYPES",
                        message = "Invalid event types: ${invalidEvents.joinToString()}"
                    )
                )
            )
        }

        val webhook = webhookService.registerWebhook(
            participantId = participant.id,
            url = request.url,
            events = request.events
        )

        logger.info("Created webhook ${webhook.id} for participant ${participant.id}")

        return ResponseEntity.status(HttpStatus.CREATED).body(
            WebhookResponse(
                id = webhook.id,
                url = webhook.url,
                events = webhook.events,
                secret = webhook.secret, // Only returned on creation
                status = webhook.status.name,
                createdAt = webhook.createdAt
            )
        )
    }

    @GetMapping
    @Operation(summary = "List webhooks", description = "List all webhook subscriptions for the authenticated participant")
    fun listWebhooks(
        @RequestHeader("X-API-Key") apiKey: String
    ): ResponseEntity<List<WebhookResponse>> {
        val participant = participantService.validateApiKey(apiKey)
            ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()

        val webhooks = webhookService.listWebhooks(participant.id)

        return ResponseEntity.ok(webhooks.map { webhook ->
            WebhookResponse(
                id = webhook.id,
                url = webhook.url,
                events = webhook.events,
                status = webhook.status.name,
                failureCount = webhook.failureCount,
                lastDeliveryAt = webhook.lastDeliveryAt,
                lastFailureAt = webhook.lastFailureAt,
                createdAt = webhook.createdAt
            )
        })
    }

    @GetMapping("/{webhookId}")
    @Operation(summary = "Get webhook details", description = "Get details of a specific webhook subscription")
    fun getWebhook(
        @RequestHeader("X-API-Key") apiKey: String,
        @PathVariable webhookId: UUID
    ): ResponseEntity<WebhookResponse> {
        val participant = participantService.validateApiKey(apiKey)
            ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()

        val webhook = webhookService.getWebhook(webhookId)
            ?: return ResponseEntity.notFound().build()

        // Verify ownership
        if (webhook.participantId != participant.id) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build()
        }

        return ResponseEntity.ok(
            WebhookResponse(
                id = webhook.id,
                url = webhook.url,
                events = webhook.events,
                status = webhook.status.name,
                failureCount = webhook.failureCount,
                lastDeliveryAt = webhook.lastDeliveryAt,
                lastFailureAt = webhook.lastFailureAt,
                lastFailureReason = webhook.lastFailureReason,
                createdAt = webhook.createdAt
            )
        )
    }

    @DeleteMapping("/{webhookId}")
    @Operation(summary = "Delete webhook", description = "Delete a webhook subscription")
    fun deleteWebhook(
        @RequestHeader("X-API-Key") apiKey: String,
        @PathVariable webhookId: UUID
    ): ResponseEntity<Void> {
        val participant = participantService.validateApiKey(apiKey)
            ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()

        val webhook = webhookService.getWebhook(webhookId)
            ?: return ResponseEntity.notFound().build()

        // Verify ownership
        if (webhook.participantId != participant.id) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build()
        }

        webhookService.deleteWebhook(webhookId)
        logger.info("Deleted webhook $webhookId")

        return ResponseEntity.noContent().build()
    }

    @PostMapping("/{webhookId}/test")
    @Operation(summary = "Send test webhook", description = "Send a test webhook to verify the endpoint is working")
    fun sendTestWebhook(
        @RequestHeader("X-API-Key") apiKey: String,
        @PathVariable webhookId: UUID
    ): ResponseEntity<WebhookDeliveryResponse> {
        val participant = participantService.validateApiKey(apiKey)
            ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()

        val webhook = webhookService.getWebhook(webhookId)
            ?: return ResponseEntity.notFound().build()

        // Verify ownership
        if (webhook.participantId != participant.id) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build()
        }

        return try {
            val delivery = webhookService.sendTestWebhook(webhookId)
            
            ResponseEntity.ok(
                WebhookDeliveryResponse(
                    id = delivery.id,
                    webhookId = delivery.webhookId,
                    eventType = delivery.eventType,
                    status = delivery.status.name,
                    attemptCount = delivery.attemptCount,
                    responseCode = delivery.responseCode,
                    deliveredAt = delivery.deliveredAt,
                    lastError = delivery.lastError,
                    createdAt = delivery.createdAt
                )
            )
        } catch (e: Exception) {
            logger.error("Test webhook failed", e)
            ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                WebhookDeliveryResponse(
                    error = ErrorResponse(
                        code = "DELIVERY_FAILED",
                        message = e.message ?: "Failed to deliver test webhook"
                    )
                )
            )
        }
    }

    @GetMapping("/{webhookId}/deliveries")
    @Operation(summary = "Get delivery history", description = "Get the delivery history for a webhook")
    fun getDeliveryHistory(
        @RequestHeader("X-API-Key") apiKey: String,
        @PathVariable webhookId: UUID
    ): ResponseEntity<List<WebhookDeliveryResponse>> {
        val participant = participantService.validateApiKey(apiKey)
            ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()

        val webhook = webhookService.getWebhook(webhookId)
            ?: return ResponseEntity.notFound().build()

        // Verify ownership
        if (webhook.participantId != participant.id) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build()
        }

        val deliveries = webhookService.getDeliveryHistory(webhookId)

        return ResponseEntity.ok(deliveries.map { delivery ->
            WebhookDeliveryResponse(
                id = delivery.id,
                webhookId = delivery.webhookId,
                eventType = delivery.eventType,
                transferId = delivery.transferId,
                status = delivery.status.name,
                attemptCount = delivery.attemptCount,
                responseCode = delivery.responseCode,
                deliveredAt = delivery.deliveredAt,
                nextRetryAt = delivery.nextRetryAt,
                lastError = delivery.lastError,
                createdAt = delivery.createdAt
            )
        })
    }

    @PostMapping("/deliveries/{deliveryId}/retry")
    @Operation(summary = "Retry failed delivery", description = "Retry a failed webhook delivery")
    fun retryDelivery(
        @RequestHeader("X-API-Key") apiKey: String,
        @PathVariable deliveryId: UUID
    ): ResponseEntity<WebhookDeliveryResponse> {
        val participant = participantService.validateApiKey(apiKey)
            ?: return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()

        return try {
            val delivery = webhookService.retryDelivery(deliveryId)
                ?: return ResponseEntity.notFound().build()

            // Verify ownership through webhook
            val webhook = webhookService.getWebhook(delivery.webhookId)
            if (webhook == null || webhook.participantId != participant.id) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build()
            }

            ResponseEntity.ok(
                WebhookDeliveryResponse(
                    id = delivery.id,
                    webhookId = delivery.webhookId,
                    eventType = delivery.eventType,
                    status = delivery.status.name,
                    attemptCount = delivery.attemptCount,
                    createdAt = delivery.createdAt
                )
            )
        } catch (e: IllegalStateException) {
            ResponseEntity.badRequest().body(
                WebhookDeliveryResponse(
                    error = ErrorResponse(
                        code = "INVALID_STATE",
                        message = e.message ?: "Cannot retry delivery"
                    )
                )
            )
        }
    }

    @GetMapping("/events")
    @Operation(summary = "List supported event types", description = "Get the list of supported webhook event types")
    fun listEventTypes(): ResponseEntity<List<String>> {
        return ResponseEntity.ok(WebhookEventType.ALL)
    }
}

// DTOs for webhook endpoints
data class CreateWebhookRequest(
    val url: String,
    val events: List<String>
)

data class WebhookResponse(
    val id: UUID? = null,
    val url: String? = null,
    val events: List<String>? = null,
    val secret: String? = null, // Only returned on creation
    val status: String? = null,
    val failureCount: Int? = null,
    val lastDeliveryAt: Instant? = null,
    val lastFailureAt: Instant? = null,
    val lastFailureReason: String? = null,
    val createdAt: Instant? = null,
    val error: ErrorResponse? = null
)

data class WebhookDeliveryResponse(
    val id: UUID? = null,
    val webhookId: UUID? = null,
    val eventType: String? = null,
    val transferId: UUID? = null,
    val status: String? = null,
    val attemptCount: Int? = null,
    val responseCode: Int? = null,
    val deliveredAt: Instant? = null,
    val nextRetryAt: Instant? = null,
    val lastError: String? = null,
    val createdAt: Instant? = null,
    val error: ErrorResponse? = null
)

