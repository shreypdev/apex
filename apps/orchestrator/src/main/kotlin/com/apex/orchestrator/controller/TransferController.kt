package com.apex.orchestrator.controller

import arrow.core.Either
import com.apex.orchestrator.domain.models.*
import com.apex.orchestrator.dto.*
import com.apex.orchestrator.service.SagaOrchestrator
import com.apex.orchestrator.service.TransferService
import com.apex.orchestrator.service.TransferError
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/v1/transfers")
@Tag(name = "Transfers", description = "Transfer management endpoints")
class TransferController(
    private val transferService: TransferService,
    private val sagaOrchestrator: SagaOrchestrator
) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    @PostMapping
    @Operation(summary = "Create a new transfer", description = "Initiates a new cross-border transfer")
    fun createTransfer(
        @RequestHeader("X-API-Key") apiKey: String,
        @RequestHeader("Idempotency-Key", required = false) idempotencyKey: String?,
        @Valid @RequestBody request: CreateTransferRequest
    ): ResponseEntity<TransferResponse> = runBlocking {
        logger.info("Creating transfer with idempotency key: $idempotencyKey")

        when (val result = transferService.createTransfer(apiKey, idempotencyKey, request)) {
            is Either.Left -> {
                logger.error("Transfer creation failed: ${result.value.message}")
                ResponseEntity.status(
                    when (result.value) {
                        is TransferError.ValidationError -> HttpStatus.BAD_REQUEST
                        is TransferError.ComplianceError -> HttpStatus.FORBIDDEN
                        is TransferError.InsufficientFundsError -> HttpStatus.PAYMENT_REQUIRED
                        else -> HttpStatus.INTERNAL_SERVER_ERROR
                    }
                ).body(
                    TransferResponse(
                        transferId = null,
                        status = TransferStatus.FAILED,
                        error = ErrorResponse(
                            code = result.value::class.simpleName ?: "UNKNOWN_ERROR",
                            message = result.value.message
                        )
                    )
                )
            }
            is Either.Right -> {
                val transfer = result.value

                // Execute saga asynchronously
                sagaOrchestrator.executeTransferSaga(transfer)

                ResponseEntity.status(HttpStatus.ACCEPTED).body(
                    TransferResponse(
                        transferId = transfer.transferId,
                        status = transfer.status,
                        reference = transfer.reference,
                        sourceAmount = transfer.sourceAmount,
                        sourceCurrency = transfer.sourceCurrency,
                        destinationAmount = transfer.destinationAmount,
                        destinationCurrency = transfer.destinationCurrency,
                        fxRate = transfer.fxRate,
                        createdAt = transfer.createdAt
                    )
                )
            }
        }
    }

    @GetMapping("/{transferId}")
    @Operation(summary = "Get transfer by ID", description = "Retrieves transfer details by ID")
    fun getTransfer(
        @RequestHeader("X-API-Key") apiKey: String,
        @PathVariable transferId: UUID
    ): ResponseEntity<TransferResponse> {
        return when (val transfer = transferService.getTransfer(apiKey, transferId)) {
            null -> ResponseEntity.notFound().build()
            else -> ResponseEntity.ok(
                TransferResponse(
                    transferId = transfer.transferId,
                    status = transfer.status,
                    reference = transfer.reference,
                    sourceAmount = transfer.sourceAmount,
                    sourceCurrency = transfer.sourceCurrency,
                    destinationAmount = transfer.destinationAmount,
                    destinationCurrency = transfer.destinationCurrency,
                    fxRate = transfer.fxRate,
                    createdAt = transfer.createdAt,
                    completedAt = transfer.completedAt,
                    failureReason = transfer.failureReason
                )
            )
        }
    }

    @GetMapping
    @Operation(summary = "List transfers", description = "Lists transfers with optional filters")
    fun listTransfers(
        @RequestHeader("X-API-Key") apiKey: String,
        @RequestParam(required = false) status: TransferStatus?,
        @RequestParam(required = false) currency: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<TransferListResponse> {
        val transfers = transferService.listTransfers(apiKey, status, currency, page, size)

        return ResponseEntity.ok(
            TransferListResponse(
                transfers = transfers.content.map { transfer ->
                    TransferResponse(
                        transferId = transfer.transferId,
                        status = transfer.status,
                        reference = transfer.reference,
                        sourceAmount = transfer.sourceAmount,
                        sourceCurrency = transfer.sourceCurrency,
                        destinationAmount = transfer.destinationAmount,
                        destinationCurrency = transfer.destinationCurrency,
                        fxRate = transfer.fxRate,
                        createdAt = transfer.createdAt,
                        completedAt = transfer.completedAt
                    )
                },
                page = page,
                size = size,
                totalElements = transfers.totalElements,
                totalPages = transfers.totalPages
            )
        )
    }

    @PostMapping("/{transferId}/cancel")
    @Operation(summary = "Cancel a transfer", description = "Attempts to cancel a pending transfer")
    fun cancelTransfer(
        @RequestHeader("X-API-Key") apiKey: String,
        @PathVariable transferId: UUID
    ): ResponseEntity<TransferResponse> = runBlocking {
        when (val result = transferService.cancelTransfer(apiKey, transferId)) {
            is Either.Left -> {
                ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    TransferResponse(
                        transferId = transferId,
                        status = null,
                        error = ErrorResponse(
                            code = "CANCELLATION_FAILED",
                            message = result.value.message
                        )
                    )
                )
            }
            is Either.Right -> {
                val transfer = result.value
                ResponseEntity.ok(
                    TransferResponse(
                        transferId = transfer.transferId,
                        status = transfer.status,
                        reference = transfer.reference,
                        sourceAmount = transfer.sourceAmount,
                        sourceCurrency = transfer.sourceCurrency,
                        destinationAmount = transfer.destinationAmount,
                        destinationCurrency = transfer.destinationCurrency
                    )
                )
            }
        }
    }

    @GetMapping("/{transferId}/events")
    @Operation(summary = "Get transfer events", description = "Retrieves the event history for a transfer")
    fun getTransferEvents(
        @RequestHeader("X-API-Key") apiKey: String,
        @PathVariable transferId: UUID
    ): ResponseEntity<TransferEventsResponse> {
        val events = transferService.getTransferEvents(apiKey, transferId)

        return if (events.isEmpty()) {
            ResponseEntity.notFound().build()
        } else {
            ResponseEntity.ok(
                TransferEventsResponse(
                    transferId = transferId,
                    events = events
                )
            )
        }
    }

    @PostMapping("/webhook/register")
    @Operation(summary = "Register webhook", description = "Register a webhook for transfer events")
    fun registerWebhook(
        @RequestHeader("X-API-Key") apiKey: String,
        @Valid @RequestBody request: WebhookRegistrationRequest
    ): ResponseEntity<WebhookRegistrationResponse> {
        val registration = transferService.registerWebhook(apiKey, request)

        return ResponseEntity.ok(
            WebhookRegistrationResponse(
                webhookId = registration.webhookId,
                url = registration.url,
                events = registration.events,
                status = registration.status
            )
        )
    }
}