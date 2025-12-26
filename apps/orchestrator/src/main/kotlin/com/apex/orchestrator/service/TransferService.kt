package com.apex.orchestrator.service

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import com.apex.orchestrator.domain.models.*
import com.apex.orchestrator.dto.*
import com.apex.orchestrator.repository.TransferRepository
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.cache.annotation.Cacheable
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

@Service
class TransferService(
    private val transferRepository: TransferRepository,
    private val participantService: ParticipantService,
    private val fxService: FXService,
    private val redisTemplate: RedisTemplate<String, String>,
    private val objectMapper: ObjectMapper
) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    @Transactional
    suspend fun createTransfer(
        apiKey: String,
        idempotencyKey: String?,
        request: CreateTransferRequest
    ): Either<TransferError, Transfer> {
        try {
            // Validate API key and get participant
            val participant = participantService.validateApiKey(apiKey)
                ?: return TransferError.ValidationError("Invalid API key").left()

            // Check idempotency
            idempotencyKey?.let {
                val existing = transferRepository.findByIdempotencyKey(it)
                if (existing != null) {
                    logger.info("Returning existing transfer for idempotency key: $it")
                    return existing.right()
                }
            }

            // Validate request
            val validationResult = validateTransferRequest(request, participant)
            if (validationResult != null) {
                return validationResult.left()
            }

            // Get FX quote if cross-currency
            var fxRate: BigDecimal? = null
            var destinationAmount: BigDecimal? = null

            if (request.sourceCurrency != request.destinationCurrency) {
                val fxQuote = fxService.getQuote(
                    request.sourceCurrency,
                    request.destinationCurrency,
                    request.amount
                )

                fxRate = fxQuote.rate
                destinationAmount = fxQuote.destinationAmount
            } else {
                destinationAmount = request.amount
            }

            // Determine transfer direction
            val direction = determineTransferDirection(
                request.sourceAccount.routingNumber,
                request.destinationAccount.routingNumber
            )

            // Create transfer entity
            val transfer = Transfer(
                participantId = participant.id,
                idempotencyKey = idempotencyKey,
                sourceCurrency = request.sourceCurrency,
                destinationCurrency = request.destinationCurrency,
                sourceAmount = request.amount,
                destinationAmount = destinationAmount,
                fxRate = fxRate,
                status = TransferStatus.PENDING,
                direction = direction,
                reference = request.reference,
                description = request.description,
                sourceAccount = AccountDetails(
                    accountNumber = request.sourceAccount.accountNumber,
                    routingNumber = request.sourceAccount.routingNumber,
                    accountName = request.sourceAccount.accountName,
                    bankName = request.sourceAccount.bankName,
                    accountType = request.sourceAccount.accountType
                ),
                destinationAccount = AccountDetails(
                    accountNumber = request.destinationAccount.accountNumber,
                    routingNumber = request.destinationAccount.routingNumber,
                    accountName = request.destinationAccount.accountName,
                    bankName = request.destinationAccount.bankName,
                    accountType = request.destinationAccount.accountType
                ),
                webhookUrl = request.webhookUrl,
                metadata = request.metadata?.let { objectMapper.writeValueAsString(it) }
            )

            val savedTransfer = transferRepository.save(transfer)

            // Cache transfer for quick lookup
            cacheTransfer(savedTransfer)

            logger.info("Created transfer: ${savedTransfer.transferId}")
            return savedTransfer.right()

        } catch (e: Exception) {
            logger.error("Error creating transfer", e)
            return TransferError.SystemError("Failed to create transfer: ${e.message}").left()
        }
    }

    fun getTransfer(apiKey: String, transferId: UUID): Transfer? {
        val participant = participantService.validateApiKey(apiKey) ?: return null
        return transferRepository.findByTransferIdAndParticipantId(transferId, participant.id)
    }

    fun listTransfers(
        apiKey: String,
        status: TransferStatus?,
        currency: String?,
        page: Int,
        size: Int
    ): Page<Transfer> {
        val participant = participantService.validateApiKey(apiKey)
            ?: return Page.empty()

        val pageable = PageRequest.of(page, size)

        return when {
            status != null -> transferRepository.findByParticipantIdAndStatus(
                participant.id,
                status,
                pageable
            )
            currency != null -> transferRepository.findByParticipantIdAndSourceCurrency(
                participant.id,
                currency,
                pageable
            )
            else -> transferRepository.findByParticipantId(participant.id, pageable)
        }
    }

    @Transactional
    suspend fun cancelTransfer(apiKey: String, transferId: UUID): Either<TransferError, Transfer> {
        val participant = participantService.validateApiKey(apiKey)
            ?: return TransferError.ValidationError("Invalid API key").left()

        val transfer = transferRepository.findByTransferIdAndParticipantId(transferId, participant.id)
            ?: return TransferError.ValidationError("Transfer not found").left()

        // Check if transfer can be cancelled
        if (transfer.status !in listOf(TransferStatus.PENDING, TransferStatus.VALIDATING)) {
            return TransferError.ValidationError(
                "Transfer cannot be cancelled in status: ${transfer.status}"
            ).left()
        }

        transfer.status = TransferStatus.CANCELLED
        val savedTransfer = transferRepository.save(transfer)

        logger.info("Cancelled transfer: ${transfer.transferId}")
        return savedTransfer.right()
    }

    fun getTransferEvents(apiKey: String, transferId: UUID): List<TransferEventDto> {
        val participant = participantService.validateApiKey(apiKey) ?: return emptyList()

        val transfer = transferRepository.findByTransferIdAndParticipantId(transferId, participant.id)
            ?: return emptyList()

        return transfer.sagaSteps.map { step ->
            TransferEventDto(
                eventId = UUID.randomUUID(),
                eventType = step.stepName,
                status = when (step.status) {
                    SagaStepStatus.COMPLETED -> TransferStatus.PROCESSING
                    SagaStepStatus.FAILED -> TransferStatus.FAILED
                    else -> TransferStatus.PROCESSING
                },
                timestamp = step.startedAt,
                details = step.errorMessage?.let { mapOf("error" to it) }
            )
        }
    }

    fun registerWebhook(
        apiKey: String,
        request: WebhookRegistrationRequest
    ): WebhookRegistrationResponse {
        val participant = participantService.validateApiKey(apiKey)
            ?: throw IllegalArgumentException("Invalid API key")

        val webhookId = UUID.randomUUID()

        // Store webhook configuration in Redis
        val webhookData = mapOf(
            "participantId" to participant.id.toString(),
            "url" to request.url,
            "events" to request.events,
            "headers" to request.headers,
            "retryConfig" to request.retryConfig
        )

        redisTemplate.opsForValue().set(
            "webhook:$webhookId",
            objectMapper.writeValueAsString(webhookData),
            Duration.ofDays(30)
        )

        return WebhookRegistrationResponse(
            webhookId = webhookId,
            url = request.url,
            events = request.events,
            status = "ACTIVE"
        )
    }

    private fun validateTransferRequest(
        request: CreateTransferRequest,
        participant: Participant
    ): TransferError? {
        // Check daily limits
        val since = Instant.now().minus(24, ChronoUnit.HOURS)
        val dailyTotal = transferRepository.sumRecentTransferAmount(
            participant.id,
            request.sourceCurrency,
            TransferStatus.COMPLETED,
            since
        )

        if (dailyTotal.add(request.amount) > participant.dailyLimit) {
            return TransferError.ValidationError("Daily transfer limit exceeded")
        }

        // Check transaction limits
        if (request.amount > participant.transactionLimit) {
            return TransferError.ValidationError("Transaction amount exceeds limit")
        }

        // Validate currencies
        val supportedCurrencies = listOf("USD", "CAD")
        if (request.sourceCurrency !in supportedCurrencies ||
            request.destinationCurrency !in supportedCurrencies) {
            return TransferError.ValidationError("Unsupported currency")
        }

        return null
    }

    private fun determineTransferDirection(
        sourceRouting: String,
        destinationRouting: String
    ): TransferDirection {
        val usRoutingPrefixes = listOf("021", "026", "121")
        val caRoutingPrefixes = listOf("000", "001", "002")

        val sourceIsUS = usRoutingPrefixes.any { sourceRouting.startsWith(it) }
        val destIsUS = usRoutingPrefixes.any { destinationRouting.startsWith(it) }

        return when {
            sourceIsUS && !destIsUS -> TransferDirection.OUTBOUND
            !sourceIsUS && destIsUS -> TransferDirection.INBOUND
            else -> TransferDirection.INTERNAL
        }
    }

    private fun cacheTransfer(transfer: Transfer) {
        try {
            val key = "transfer:${transfer.transferId}"
            val value = objectMapper.writeValueAsString(transfer)
            redisTemplate.opsForValue().set(key, value, Duration.ofHours(24))
        } catch (e: Exception) {
            logger.warn("Failed to cache transfer", e)
        }
    }

    @Cacheable("transfers")
    fun getCachedTransfer(transferId: UUID): Transfer? {
        val key = "transfer:$transferId"
        val value = redisTemplate.opsForValue().get(key) ?: return null
        return try {
            objectMapper.readValue(value, Transfer::class.java)
        } catch (e: Exception) {
            logger.warn("Failed to deserialize cached transfer", e)
            null
        }
    }
}

// Placeholder services - would be separate microservices in production
@Service
class ParticipantService {
    // Test participant ID - matches the seeded participant in V1__baseline_schema.sql
    companion object {
        val TEST_PARTICIPANT_ID: UUID = UUID.fromString("00000000-0000-0000-0000-000000000001")
    }
    
    fun validateApiKey(apiKey: String): Participant? {
        // In production, this would validate against database
        // For now, accept any key starting with "test_" and use the seeded participant
        return if (apiKey.startsWith("test_")) {
            Participant(
                id = TEST_PARTICIPANT_ID,
                name = "Test Participant",
                dailyLimit = BigDecimal("1000000"),
                transactionLimit = BigDecimal("100000")
            )
        } else null
    }
}

@Service
class FXService {
    fun getQuote(sourceCurrency: String, destCurrency: String, amount: BigDecimal): FXQuote {
        // Mock FX rate - in production would call FX service
        val rate = when {
            sourceCurrency == "USD" && destCurrency == "CAD" -> BigDecimal("1.35")
            sourceCurrency == "CAD" && destCurrency == "USD" -> BigDecimal("0.74")
            else -> BigDecimal.ONE
        }

        return FXQuote(
            rate = rate,
            destinationAmount = amount.multiply(rate),
            fee = amount.multiply(BigDecimal("0.002")) // 0.2% fee
        )
    }
}

data class Participant(
    val id: UUID,
    val name: String,
    val dailyLimit: BigDecimal,
    val transactionLimit: BigDecimal
)

data class FXQuote(
    val rate: BigDecimal,
    val destinationAmount: BigDecimal,
    val fee: BigDecimal
)