package apex.treasury.dto

import java.math.BigDecimal
import java.time.Instant
import java.util.*

// Request DTOs
data class ReserveRequest(
    val transferId: UUID,
    val currency: String,
    val amount: BigDecimal,
    val ttlSeconds: Long = 300 // 5 minutes default
)

data class ReleaseRequest(
    val reservationId: UUID,
    val confirm: Boolean = true // true = deduct from pool, false = release back
)

data class DepositRequest(
    val currency: String,
    val amount: BigDecimal,
    val description: String? = null
)

data class WithdrawRequest(
    val currency: String,
    val amount: BigDecimal,
    val description: String? = null
)

// Response DTOs
data class PoolResponse(
    val id: UUID,
    val currency: String,
    val totalBalance: BigDecimal,
    val availableBalance: BigDecimal,
    val reservedBalance: BigDecimal,
    val status: String,
    val utilizationPercent: BigDecimal,
    val updatedAt: Instant
)

data class ReservationResponse(
    val id: UUID,
    val transferId: UUID,
    val currency: String,
    val amount: BigDecimal,
    val status: String,
    val expiresAt: Instant,
    val createdAt: Instant
)

data class TransactionResponse(
    val id: UUID,
    val poolId: UUID,
    val type: String,
    val amount: BigDecimal,
    val balanceBefore: BigDecimal,
    val balanceAfter: BigDecimal,
    val referenceId: UUID?,
    val description: String?,
    val createdAt: Instant
)

data class HealthResponse(
    val status: String,
    val service: String = "treasury-service",
    val timestamp: Instant = Instant.now(),
    val pools: Map<String, PoolHealthInfo>? = null
)

data class PoolHealthInfo(
    val status: String,
    val availableBalance: BigDecimal,
    val utilizationPercent: BigDecimal
)

