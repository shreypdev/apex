package apex.ledger.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.*

// Request DTOs
data class CreateAccountRequest(
    val accountNumber: String,
    val routingNumber: String,
    val currency: String,
    val accountType: String,
    val ownerName: String,
    val initialBalance: BigDecimal = BigDecimal.ZERO
)

data class TransferRequest(
    val sourceAccountId: UUID,
    val destinationAccountId: UUID,
    val amount: BigDecimal,
    val currency: String,
    val referenceId: String? = null,
    val description: String? = null
)

data class AdjustmentRequest(
    val accountId: UUID,
    val amount: BigDecimal,
    val currency: String,
    val type: String, // DEBIT or CREDIT
    val referenceId: String? = null,
    val description: String? = null
)

// Response DTOs
data class AccountResponse(
    val id: UUID,
    val accountNumber: String,
    val routingNumber: String,
    val currency: String,
    val accountType: String,
    val ownerName: String,
    val status: String,
    val createdAt: Instant
)

data class BalanceResponse(
    val accountId: UUID,
    val currency: String,
    val available: BigDecimal,
    val pending: BigDecimal,
    val reserved: BigDecimal,
    val total: BigDecimal,
    val updatedAt: Instant
)

data class TransactionResponse(
    val id: UUID,
    val type: String,
    val status: String,
    val amount: BigDecimal,
    val currency: String,
    val sourceAccountId: UUID?,
    val destinationAccountId: UUID?,
    val referenceId: String?,
    val description: String?,
    val createdAt: Instant
)

data class LedgerEntryResponse(
    val id: UUID,
    val transactionId: UUID,
    val accountId: UUID,
    val entryType: String,
    val amount: BigDecimal,
    val currency: String,
    val balanceBefore: BigDecimal,
    val balanceAfter: BigDecimal,
    val description: String?,
    val createdAt: Instant
)

data class HealthResponse(
    val status: String,
    val service: String = "ledger-service",
    val timestamp: Instant = Instant.now()
)

