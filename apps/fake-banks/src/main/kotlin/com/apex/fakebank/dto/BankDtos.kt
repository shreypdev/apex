package com.apex.fakebank.dto

import com.apex.fakebank.domain.TransferType
import com.fasterxml.jackson.annotation.JsonProperty
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.DecimalMin
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class BankInfoResponse(
    val bankName: String,
    val bankType: String,
    val country: String,
    val currency: String,
    val capabilities: List<String>,
    val apiVersion: String
)

data class AccountVerificationRequest(
    @field:NotBlank(message = "Routing number is required")
    @JsonProperty("routing_number")
    val routingNumber: String,

    @field:NotBlank(message = "Account number is required")
    @JsonProperty("account_number")
    val accountNumber: String,

    @JsonProperty("account_name")
    val accountName: String? = null
)

data class AccountVerificationResponse(
    val verified: Boolean,
    @JsonProperty("account_status")
    val accountStatus: String? = null,
    @JsonProperty("account_type")
    val accountType: String? = null,
    @JsonProperty("name_match")
    val nameMatch: String? = null,
    val currency: String? = null,
    @JsonProperty("verification_id")
    val verificationId: UUID? = null,
    val error: String? = null,
    val message: String? = null
)

data class BalanceCheckRequest(
    @field:NotBlank(message = "Routing number is required")
    @JsonProperty("routing_number")
    val routingNumber: String,

    @field:NotBlank(message = "Account number is required")
    @JsonProperty("account_number")
    val accountNumber: String
)

data class BalanceResponse(
    @JsonProperty("account_number")
    val accountNumber: String,
    @JsonProperty("current_balance")
    val currentBalance: BigDecimal,
    @JsonProperty("available_balance")
    val availableBalance: BigDecimal,
    val currency: String,
    @JsonProperty("as_of")
    val asOf: Instant
)

data class TransferRequest(
    @field:NotNull(message = "Transfer type is required")
    @JsonProperty("transfer_type")
    val transferType: TransferType,

    @field:NotBlank(message = "Routing number is required")
    @JsonProperty("routing_number")
    val routingNumber: String,

    @field:NotBlank(message = "Account number is required")
    @JsonProperty("account_number")
    val accountNumber: String,

    @field:NotNull(message = "Amount is required")
    @field:DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    val amount: BigDecimal,

    val currency: String? = null,

    @field:NotBlank(message = "Reference is required")
    val reference: String,

    @JsonProperty("webhook_url")
    val webhookUrl: String? = null,

    @JsonProperty("idempotency_key")
    val idempotencyKey: String? = null
)

data class TransferResponse(
    @JsonProperty("transfer_id")
    val transferId: UUID,
    val status: String,
    @JsonProperty("transfer_type")
    val transferType: TransferType? = null,
    val amount: BigDecimal? = null,
    val currency: String? = null,
    val reference: String? = null,
    @JsonProperty("created_at")
    val createdAt: Instant? = null,
    @JsonProperty("estimated_completion")
    val estimatedCompletion: Instant? = null,
    @JsonProperty("failure_reason")
    val failureReason: String? = null
) {
    companion object {
        private val mapper: ObjectMapper = jacksonObjectMapper().apply {
            registerModule(JavaTimeModule())
            registerKotlinModule()
        }

        fun fromJson(json: String): TransferResponse {
            return mapper.readValue(json, TransferResponse::class.java)
        }
    }

    fun toJson(): String {
        return mapper.writeValueAsString(this)
    }
}

data class TransferStatusResponse(
    @JsonProperty("transfer_id")
    val transferId: UUID,
    val status: String,
    @JsonProperty("transfer_type")
    val transferType: TransferType,
    val amount: BigDecimal,
    val currency: String,
    val reference: String,
    @JsonProperty("created_at")
    val createdAt: Instant,
    @JsonProperty("completed_at")
    val completedAt: Instant? = null,
    @JsonProperty("bank_reference")
    val bankReference: String? = null
)

data class WebhookPayload(
    @JsonProperty("transfer_id")
    val transferId: UUID,
    val status: String,
    @JsonProperty("transfer_type")
    val transferType: TransferType,
    val amount: BigDecimal,
    val currency: String,
    val reference: String,
    @JsonProperty("completed_at")
    val completedAt: Instant,
    @JsonProperty("bank_reference")
    val bankReference: String
)

data class WebhookRegistrationRequest(
    @field:NotBlank(message = "Webhook URL is required")
    @JsonProperty("webhook_url")
    val url: String,

    @field:NotNull(message = "Events list is required")
    val events: List<String>,

    val headers: Map<String, String>? = null
)

data class WebhookRegistrationResponse(
    @JsonProperty("webhook_id")
    val webhookId: UUID,
    @JsonProperty("webhook_url")
    val webhookUrl: String,
    val events: List<String>,
    val status: String,
    @JsonProperty("created_at")
    val createdAt: Instant
)

data class AccountSummary(
    @JsonProperty("account_number")
    val accountNumber: String,
    @JsonProperty("routing_number")
    val routingNumber: String,
    @JsonProperty("account_holder_name")
    val accountHolderName: String,
    @JsonProperty("bank_name")
    val bankName: String,
    val balance: BigDecimal,
    val currency: String,
    val country: String,
    val status: String
)

private val mapper: ObjectMapper = jacksonObjectMapper()