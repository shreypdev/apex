package com.apex.orchestrator.service

import com.apex.orchestrator.domain.models.*
import com.apex.orchestrator.repository.*
import com.fasterxml.jackson.databind.ObjectMapper
import kotlinx.coroutines.*
import org.slf4j.LoggerFactory
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.web.client.RestTemplate
import java.security.SecureRandom
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

@Service
class WebhookDeliveryService(
    private val webhookRepository: WebhookSubscriptionRepository,
    private val deliveryRepository: WebhookDeliveryRepository,
    private val objectMapper: ObjectMapper
) {
    private val logger = LoggerFactory.getLogger(this::class.java)
    private val restTemplate = RestTemplate()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    companion object {
        // Retry delays in minutes: 1, 5, 30, 120 (2hr), 1440 (24hr)
        val RETRY_DELAYS_MINUTES = listOf(1L, 5L, 30L, 120L, 1440L)
        const val MAX_RETRIES = 5
        const val FAILURE_THRESHOLD = 10 // Disable webhook after 10 consecutive failures
        const val DELIVERY_TIMEOUT_MS = 30000L
        const val SIGNATURE_ALGORITHM = "HmacSHA256"
    }

    /**
     * Generate a secure webhook secret
     */
    fun generateWebhookSecret(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return "whsec_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    /**
     * Register a new webhook subscription
     */
    fun registerWebhook(
        participantId: UUID,
        url: String,
        events: List<String>
    ): WebhookSubscription {
        val secret = generateWebhookSecret()
        
        val webhook = WebhookSubscription(
            participantId = participantId,
            url = url,
            secret = secret,
            events = events,
            status = WebhookStatus.ACTIVE
        )
        
        val saved = webhookRepository.save(webhook)
        logger.info("Registered webhook ${saved.id} for participant $participantId")
        return saved
    }

    /**
     * Get webhook by ID
     */
    fun getWebhook(webhookId: UUID): WebhookSubscription? {
        return webhookRepository.findById(webhookId).orElse(null)
    }

    /**
     * List webhooks for a participant
     */
    fun listWebhooks(participantId: UUID): List<WebhookSubscription> {
        return webhookRepository.findByParticipantId(participantId)
    }

    /**
     * Delete a webhook
     */
    fun deleteWebhook(webhookId: UUID): Boolean {
        return if (webhookRepository.existsById(webhookId)) {
            webhookRepository.deleteById(webhookId)
            logger.info("Deleted webhook $webhookId")
            true
        } else {
            false
        }
    }

    /**
     * Queue a webhook delivery for a transfer event
     */
    fun queueDelivery(
        participantId: UUID,
        eventType: String,
        transferId: UUID,
        eventData: Map<String, Any>
    ): List<WebhookDelivery> {
        val webhooks = webhookRepository.findActiveByParticipantAndEvent(participantId, eventType)
        
        if (webhooks.isEmpty()) {
            logger.debug("No active webhooks for participant $participantId event $eventType")
            return emptyList()
        }

        val payload = objectMapper.writeValueAsString(
            mapOf(
                "id" to UUID.randomUUID().toString(),
                "type" to eventType,
                "created" to Instant.now().toString(),
                "data" to mapOf(
                    "transfer_id" to transferId.toString()
                ) + eventData
            )
        )

        return webhooks.map { webhook ->
            val delivery = WebhookDelivery(
                webhookId = webhook.id,
                eventType = eventType,
                transferId = transferId,
                payload = payload,
                status = DeliveryStatus.PENDING
            )
            deliveryRepository.save(delivery).also {
                logger.info("Queued webhook delivery ${it.id} for webhook ${webhook.id}")
            }
        }
    }

    /**
     * Send a test webhook to verify endpoint
     */
    fun sendTestWebhook(webhookId: UUID): WebhookDelivery {
        val webhook = webhookRepository.findById(webhookId).orElseThrow {
            IllegalArgumentException("Webhook not found: $webhookId")
        }

        val testPayload = objectMapper.writeValueAsString(
            mapOf(
                "id" to UUID.randomUUID().toString(),
                "type" to "webhook.test",
                "created" to Instant.now().toString(),
                "data" to mapOf(
                    "message" to "This is a test webhook from APEX",
                    "webhook_id" to webhookId.toString()
                )
            )
        )

        val delivery = WebhookDelivery(
            webhookId = webhookId,
            eventType = "webhook.test",
            transferId = UUID.randomUUID(), // Dummy ID for test
            payload = testPayload,
            status = DeliveryStatus.PENDING
        )
        
        val saved = deliveryRepository.save(delivery)
        
        // Deliver synchronously for test
        return deliverWebhook(saved, webhook)
    }

    /**
     * Process pending deliveries (called by scheduler)
     */
    @Scheduled(fixedDelay = 5000) // Every 5 seconds
    fun processPendingDeliveries() {
        val pending = deliveryRepository.findPendingDeliveries()
        val retries = deliveryRepository.findPendingRetries(Instant.now())
        
        val allToProcess = (pending + retries).take(100) // Process max 100 at a time
        
        if (allToProcess.isNotEmpty()) {
            logger.debug("Processing ${allToProcess.size} webhook deliveries")
        }

        allToProcess.forEach { delivery ->
            scope.launch {
                try {
                    val webhook = webhookRepository.findById(delivery.webhookId).orElse(null)
                    if (webhook != null && webhook.status == WebhookStatus.ACTIVE) {
                        deliverWebhook(delivery, webhook)
                    } else {
                        // Webhook deleted or disabled, mark delivery as failed
                        delivery.status = DeliveryStatus.FAILED
                        delivery.lastError = "Webhook no longer active"
                        delivery.updatedAt = Instant.now()
                        deliveryRepository.save(delivery)
                    }
                } catch (e: Exception) {
                    logger.error("Error processing delivery ${delivery.id}", e)
                }
            }
        }
    }

    /**
     * Deliver a single webhook
     */
    fun deliverWebhook(delivery: WebhookDelivery, webhook: WebhookSubscription): WebhookDelivery {
        delivery.attemptCount++
        delivery.updatedAt = Instant.now()

        try {
            val timestamp = Instant.now().epochSecond
            val signature = generateSignature(webhook.secret, timestamp, delivery.payload)

            val headers = HttpHeaders().apply {
                contentType = MediaType.APPLICATION_JSON
                set("X-APEX-Signature", signature)
                set("X-APEX-Timestamp", timestamp.toString())
                set("X-APEX-Delivery-ID", delivery.id.toString())
                set("X-APEX-Event", delivery.eventType)
                set("User-Agent", "APEX-Webhooks/1.0")
            }

            val request = HttpEntity(delivery.payload, headers)

            logger.info("Delivering webhook to ${webhook.url} (attempt ${delivery.attemptCount})")
            
            val response = restTemplate.exchange(
                webhook.url,
                HttpMethod.POST,
                request,
                String::class.java
            )

            delivery.responseCode = response.statusCode.value()
            delivery.responseBody = response.body?.take(1000) // Store first 1000 chars

            if (response.statusCode.is2xxSuccessful) {
                delivery.status = DeliveryStatus.DELIVERED
                delivery.deliveredAt = Instant.now()
                
                // Update webhook success stats
                webhook.lastDeliveryAt = Instant.now()
                webhook.failureCount = 0
                webhook.updatedAt = Instant.now()
                webhookRepository.save(webhook)
                
                logger.info("Webhook delivered successfully: ${delivery.id}")
            } else {
                handleDeliveryFailure(delivery, webhook, "HTTP ${response.statusCode.value()}")
            }

        } catch (e: Exception) {
            handleDeliveryFailure(delivery, webhook, e.message ?: "Unknown error")
        }

        return deliveryRepository.save(delivery)
    }

    /**
     * Handle a failed delivery - schedule retry or mark as failed
     */
    private fun handleDeliveryFailure(
        delivery: WebhookDelivery, 
        webhook: WebhookSubscription, 
        error: String
    ) {
        delivery.lastError = error.take(500)
        
        if (delivery.attemptCount < MAX_RETRIES) {
            // Schedule retry
            val delayMinutes = RETRY_DELAYS_MINUTES.getOrElse(delivery.attemptCount - 1) { 1440L }
            delivery.status = DeliveryStatus.RETRYING
            delivery.nextRetryAt = Instant.now().plus(delayMinutes, ChronoUnit.MINUTES)
            logger.warn("Webhook delivery ${delivery.id} failed, retry scheduled in $delayMinutes minutes: $error")
        } else {
            // Max retries exceeded
            delivery.status = DeliveryStatus.FAILED
            logger.error("Webhook delivery ${delivery.id} failed after ${delivery.attemptCount} attempts: $error")
        }

        // Update webhook failure stats
        webhook.failureCount++
        webhook.lastFailureAt = Instant.now()
        webhook.lastFailureReason = error.take(200)
        webhook.updatedAt = Instant.now()

        // Disable webhook if too many consecutive failures
        if (webhook.failureCount >= FAILURE_THRESHOLD) {
            webhook.status = WebhookStatus.DISABLED
            logger.warn("Webhook ${webhook.id} disabled due to ${webhook.failureCount} consecutive failures")
        }
        
        webhookRepository.save(webhook)
    }

    /**
     * Generate HMAC-SHA256 signature for webhook payload
     * Format: t={timestamp},v1={signature}
     */
    fun generateSignature(secret: String, timestamp: Long, payload: String): String {
        val signedPayload = "$timestamp.$payload"
        
        val mac = Mac.getInstance(SIGNATURE_ALGORITHM)
        val secretKey = SecretKeySpec(secret.toByteArray(Charsets.UTF_8), SIGNATURE_ALGORITHM)
        mac.init(secretKey)
        
        val signature = mac.doFinal(signedPayload.toByteArray(Charsets.UTF_8))
        val signatureHex = signature.joinToString("") { "%02x".format(it) }
        
        return "t=$timestamp,v1=$signatureHex"
    }

    /**
     * Verify a webhook signature (for documentation/SDK purposes)
     */
    fun verifySignature(
        secret: String, 
        signatureHeader: String, 
        payload: String,
        toleranceSeconds: Long = 300
    ): Boolean {
        val parts = signatureHeader.split(",").associate {
            val (key, value) = it.split("=", limit = 2)
            key to value
        }

        val timestamp = parts["t"]?.toLongOrNull() ?: return false
        val expectedSignature = parts["v1"] ?: return false

        // Check timestamp tolerance (prevent replay attacks)
        val now = Instant.now().epochSecond
        if (kotlin.math.abs(now - timestamp) > toleranceSeconds) {
            return false
        }

        // Compute expected signature
        val computed = generateSignature(secret, timestamp, payload)
        val computedSignature = computed.split(",").find { it.startsWith("v1=") }
            ?.removePrefix("v1=") ?: return false

        return expectedSignature == computedSignature
    }

    /**
     * Get delivery history for a webhook
     */
    fun getDeliveryHistory(webhookId: UUID): List<WebhookDelivery> {
        return deliveryRepository.findByWebhookId(webhookId)
    }

    /**
     * Retry a specific failed delivery
     */
    fun retryDelivery(deliveryId: UUID): WebhookDelivery? {
        val delivery = deliveryRepository.findById(deliveryId).orElse(null) ?: return null
        
        if (delivery.status != DeliveryStatus.FAILED) {
            throw IllegalStateException("Can only retry failed deliveries")
        }

        delivery.status = DeliveryStatus.PENDING
        delivery.attemptCount = 0
        delivery.nextRetryAt = null
        delivery.updatedAt = Instant.now()
        
        return deliveryRepository.save(delivery)
    }
}

