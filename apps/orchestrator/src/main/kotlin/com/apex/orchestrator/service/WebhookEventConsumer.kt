package com.apex.orchestrator.service

import com.apex.orchestrator.domain.models.TransferStatus
import com.apex.orchestrator.domain.models.WebhookEventType
import com.apex.orchestrator.repository.TransferRepository
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Service
import java.util.UUID

/**
 * Kafka consumer that listens for transfer events and triggers webhook deliveries
 */
@Service
class WebhookEventConsumer(
    private val webhookDeliveryService: WebhookDeliveryService,
    private val transferRepository: TransferRepository,
    private val objectMapper: ObjectMapper
) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    /**
     * Listen for transfer events from Kafka and queue webhook deliveries
     */
    @KafkaListener(
        topics = ["transfers"],
        groupId = "webhook-delivery-service",
        containerFactory = "kafkaListenerContainerFactory"
    )
    fun handleTransferEvent(event: TransferEvent) {
        logger.info("Received transfer event: ${event.transferId} status=${event.status}")

        try {
            // Get the full transfer details
            val transfer = transferRepository.findByTransferId(event.transferId)
            if (transfer == null) {
                logger.warn("Transfer not found for event: ${event.transferId}")
                return
            }

            // Map transfer status to webhook event type
            val eventType = mapStatusToEventType(event.status)
            if (eventType == null) {
                logger.debug("No webhook event type for status: ${event.status}")
                return
            }

            // Build event data
            val eventData = buildEventData(transfer, event)

            // Queue webhook deliveries for all matching subscriptions
            val deliveries = webhookDeliveryService.queueDelivery(
                participantId = transfer.participantId,
                eventType = eventType,
                transferId = transfer.transferId,
                eventData = eventData
            )

            logger.info("Queued ${deliveries.size} webhook deliveries for transfer ${event.transferId}")

        } catch (e: Exception) {
            logger.error("Error processing transfer event for webhooks", e)
            // Don't rethrow - we don't want to block other events
        }
    }

    /**
     * Map transfer status to webhook event type
     */
    private fun mapStatusToEventType(status: TransferStatus): String? {
        return when (status) {
            TransferStatus.PENDING -> WebhookEventType.TRANSFER_CREATED
            TransferStatus.PROCESSING -> WebhookEventType.TRANSFER_PROCESSING
            TransferStatus.COMPLETED -> WebhookEventType.TRANSFER_COMPLETED
            TransferStatus.FAILED -> WebhookEventType.TRANSFER_FAILED
            TransferStatus.CANCELLED -> WebhookEventType.TRANSFER_CANCELLED
            else -> null
        }
    }

    /**
     * Build event data payload for webhook
     */
    private fun buildEventData(
        transfer: com.apex.orchestrator.domain.models.Transfer,
        event: TransferEvent
    ): Map<String, Any> {
        val data = mutableMapOf<String, Any>(
            "status" to event.status.name.lowercase(),
            "reference" to transfer.reference,
            "source_currency" to transfer.sourceCurrency,
            "destination_currency" to transfer.destinationCurrency,
            "source_amount" to transfer.sourceAmount.toPlainString(),
            "created_at" to transfer.createdAt.toString()
        )

        // Add destination amount if available
        transfer.destinationAmount?.let {
            data["destination_amount"] = it.toPlainString()
        }

        // Add FX rate if cross-currency
        transfer.fxRate?.let {
            data["fx_rate"] = it.toPlainString()
        }

        // Add completion time if completed
        transfer.completedAt?.let {
            data["completed_at"] = it.toString()
        }

        // Add failure reason if failed
        if (event.status == TransferStatus.FAILED) {
            event.failureReason?.let {
                data["failure_reason"] = it
            }
            transfer.failureReason?.let {
                data["failure_reason"] = it
            }
        }

        return data
    }
}

