package apex.fx.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.*

// Request DTOs
data class QuoteRequest(
    val sourceCurrency: String,
    val targetCurrency: String,
    val sourceAmount: BigDecimal
)

data class AcceptQuoteRequest(
    val quoteId: String,
    val transferId: UUID
)

data class ConvertRequest(
    val sourceCurrency: String,
    val targetCurrency: String,
    val sourceAmount: BigDecimal
)

data class UpdateRateRequest(
    val sourceCurrency: String,
    val targetCurrency: String,
    val rate: BigDecimal
)

// Response DTOs
data class RateResponse(
    val sourceCurrency: String,
    val targetCurrency: String,
    val rate: BigDecimal,
    val bidRate: BigDecimal,
    val askRate: BigDecimal,
    val spreadBps: Int,
    val timestamp: Instant
)

data class QuoteResponse(
    val quoteId: String,
    val sourceCurrency: String,
    val targetCurrency: String,
    val sourceAmount: BigDecimal,
    val targetAmount: BigDecimal,
    val rate: BigDecimal,
    val status: String,
    val expiresAt: Instant,
    val createdAt: Instant
)

data class AcceptQuoteResponse(
    val quoteId: String,
    val transferId: UUID,
    val rate: BigDecimal,
    val sourceAmount: BigDecimal,
    val targetAmount: BigDecimal,
    val acceptedAt: Instant
)

data class ConvertResponse(
    val sourceCurrency: String,
    val targetCurrency: String,
    val sourceAmount: BigDecimal,
    val targetAmount: BigDecimal,
    val rate: BigDecimal,
    val timestamp: Instant
)

data class HealthResponse(
    val status: String,
    val service: String = "fx-service",
    val timestamp: Instant = Instant.now()
)
