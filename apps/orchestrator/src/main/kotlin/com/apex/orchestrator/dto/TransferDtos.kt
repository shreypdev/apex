package com.apex.orchestrator.dto

import com.apex.orchestrator.domain.models.TransferStatus
import jakarta.validation.constraints.*
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class CreateTransferRequest(
    @field:NotBlank(message = "Source currency is required")
    @field:Size(min = 3, max = 3, message = "Currency must be 3 characters")
    val sourceCurrency: String,

    @field:NotBlank(message = "Destination currency is required")
    @field:Size(min = 3, max = 3, message = "Currency must be 3 characters")
    val destinationCurrency: String,

    @field:NotNull(message = "Amount is required")
    @field:DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    @field:DecimalMax(value = "10000000", message = "Amount exceeds maximum allowed")
    val amount: BigDecimal,

    @field:NotBlank(message = "Reference is required")
    val reference: String,

    val description: String? = null,

    @field:NotNull(message = "Source account is required")
    val sourceAccount: AccountDto,

    @field:NotNull(message = "Destination account is required")
    val destinationAccount: AccountDto,

    val webhookUrl: String? = null,

    val metadata: Map<String, Any>? = null
)

data class AccountDto(
    @field:NotBlank(message = "Account number is required")
    val accountNumber: String,

    @field:NotBlank(message = "Routing number is required")
    val routingNumber: String,

    val accountName: String? = null,
    val bankName: String? = null,
    val accountType: String? = null
)

data class TransferResponse(
    val transferId: UUID?,
    val status: TransferStatus?,
    val reference: String? = null,
    val sourceAmount: BigDecimal? = null,
    val sourceCurrency: String? = null,
    val destinationAmount: BigDecimal? = null,
    val destinationCurrency: String? = null,
    val fxRate: BigDecimal? = null,
    val createdAt: Instant? = null,
    val completedAt: Instant? = null,
    val failureReason: String? = null,
    val error: ErrorResponse? = null
)

data class TransferListResponse(
    val transfers: List<TransferResponse>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int
)

data class TransferEventsResponse(
    val transferId: UUID,
    val events: List<TransferEventDto>
)

data class TransferEventDto(
    val eventId: UUID,
    val eventType: String,
    val status: TransferStatus,
    val timestamp: Instant,
    val details: Map<String, Any>? = null
)

data class WebhookRegistrationRequest(
    @field:NotBlank(message = "Webhook URL is required")
    @field:Pattern(
        regexp = "^https?://.*",
        message = "Webhook URL must be a valid HTTP/HTTPS URL"
    )
    val url: String,

    @field:NotEmpty(message = "At least one event type is required")
    val events: List<String>,

    val headers: Map<String, String>? = null,

    val retryConfig: RetryConfig? = null
)

data class RetryConfig(
    val maxAttempts: Int = 3,
    val backoffMultiplier: Double = 2.0,
    val initialDelayMs: Long = 1000
)

data class WebhookRegistrationResponse(
    val webhookId: UUID,
    val url: String,
    val events: List<String>,
    val status: String,
    val createdAt: Instant = Instant.now()
)

data class ErrorResponse(
    val code: String,
    val message: String,
    val details: Map<String, Any>? = null,
    val timestamp: Instant = Instant.now()
)

data class QuoteRequest(
    @field:NotBlank(message = "Source currency is required")
    val sourceCurrency: String,

    @field:NotBlank(message = "Destination currency is required")
    val destinationCurrency: String,

    @field:NotNull(message = "Amount is required")
    @field:DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    val amount: BigDecimal
)

data class QuoteResponse(
    val quoteId: UUID,
    val sourceCurrency: String,
    val destinationCurrency: String,
    val sourceAmount: BigDecimal,
    val destinationAmount: BigDecimal,
    val fxRate: BigDecimal,
    val fee: BigDecimal,
    val expiresAt: Instant,
    val createdAt: Instant = Instant.now()
)