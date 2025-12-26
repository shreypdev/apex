package apex.treasury.service

import apex.treasury.domain.*
import apex.treasury.dto.*
import apex.treasury.repository.*
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.util.*

@Service
class TreasuryService(
    private val poolRepository: LiquidityPoolRepository,
    private val reservationRepository: ReservationRepository,
    private val transactionRepository: PoolTransactionRepository
) {
    private val logger = LoggerFactory.getLogger(TreasuryService::class.java)
    
    // Get all pools
    fun getAllPools(): List<PoolResponse> {
        return poolRepository.findAll().map { it.toResponse() }
    }
    
    // Get pool by currency
    fun getPool(currency: String): PoolResponse? {
        return poolRepository.findByCurrency(currency.uppercase())?.toResponse()
    }
    
    // Reserve funds for a transfer
    @Transactional
    fun reserve(request: ReserveRequest): ReservationResponse {
        val currency = request.currency.uppercase()
        val pool = poolRepository.findByCurrencyForUpdate(currency)
            ?: throw IllegalArgumentException("Pool not found for currency: $currency")
        
        if (pool.status != PoolStatus.ACTIVE) {
            throw IllegalStateException("Pool is not active: ${pool.status}")
        }
        
        if (pool.availableBalance < request.amount) {
            throw IllegalStateException("Insufficient liquidity. Available: ${pool.availableBalance}, Requested: ${request.amount}")
        }
        
        // Create reservation
        val reservation = Reservation(
            transferId = request.transferId,
            currency = currency,
            amount = request.amount,
            status = ReservationStatus.PENDING,
            expiresAt = Instant.now().plusSeconds(request.ttlSeconds)
        )
        
        // Update pool balances
        val balanceBefore = pool.availableBalance
        pool.availableBalance = pool.availableBalance.subtract(request.amount)
        pool.reservedBalance = pool.reservedBalance.add(request.amount)
        
        poolRepository.save(pool)
        val savedReservation = reservationRepository.save(reservation)
        
        // Record transaction
        transactionRepository.save(PoolTransaction(
            poolId = pool.id,
            type = TransactionType.RESERVE,
            amount = request.amount,
            balanceBefore = balanceBefore,
            balanceAfter = pool.availableBalance,
            referenceId = reservation.id,
            description = "Reserve for transfer ${request.transferId}"
        ))
        
        logger.info("Reserved ${request.amount} $currency for transfer ${request.transferId}")
        return savedReservation.toResponse()
    }
    
    // Release or confirm a reservation
    @Transactional
    fun release(request: ReleaseRequest): ReservationResponse {
        val reservation = reservationRepository.findById(request.reservationId)
            .orElseThrow { IllegalArgumentException("Reservation not found: ${request.reservationId}") }
        
        if (reservation.status != ReservationStatus.PENDING) {
            throw IllegalStateException("Reservation is not pending: ${reservation.status}")
        }
        
        val pool = poolRepository.findByCurrencyForUpdate(reservation.currency)
            ?: throw IllegalStateException("Pool not found for reservation currency")
        
        val balanceBefore = pool.availableBalance
        
        if (request.confirm) {
            // Confirm: deduct from total (funds are being used)
            pool.totalBalance = pool.totalBalance.subtract(reservation.amount)
            pool.reservedBalance = pool.reservedBalance.subtract(reservation.amount)
            reservation.status = ReservationStatus.CONFIRMED
            
            transactionRepository.save(PoolTransaction(
                poolId = pool.id,
                type = TransactionType.WITHDRAWAL,
                amount = reservation.amount,
                balanceBefore = balanceBefore,
                balanceAfter = pool.availableBalance,
                referenceId = reservation.id,
                description = "Confirmed reservation for transfer ${reservation.transferId}"
            ))
            
            logger.info("Confirmed reservation ${reservation.id} - ${reservation.amount} ${reservation.currency} withdrawn")
        } else {
            // Release: return to available (transfer cancelled/failed)
            pool.availableBalance = pool.availableBalance.add(reservation.amount)
            pool.reservedBalance = pool.reservedBalance.subtract(reservation.amount)
            reservation.status = ReservationStatus.RELEASED
            
            transactionRepository.save(PoolTransaction(
                poolId = pool.id,
                type = TransactionType.RELEASE,
                amount = reservation.amount,
                balanceBefore = balanceBefore,
                balanceAfter = pool.availableBalance,
                referenceId = reservation.id,
                description = "Released reservation for transfer ${reservation.transferId}"
            ))
            
            logger.info("Released reservation ${reservation.id} - ${reservation.amount} ${reservation.currency} returned to pool")
        }
        
        poolRepository.save(pool)
        return reservationRepository.save(reservation).toResponse()
    }
    
    // Deposit funds into a pool
    @Transactional
    fun deposit(request: DepositRequest): PoolResponse {
        val currency = request.currency.uppercase()
        val pool = poolRepository.findByCurrencyForUpdate(currency)
            ?: createPool(currency)
        
        val balanceBefore = pool.availableBalance
        pool.totalBalance = pool.totalBalance.add(request.amount)
        pool.availableBalance = pool.availableBalance.add(request.amount)
        
        if (pool.status == PoolStatus.DEPLETED && pool.availableBalance > pool.minBalance) {
            pool.status = PoolStatus.ACTIVE
        }
        
        val savedPool = poolRepository.save(pool)
        
        transactionRepository.save(PoolTransaction(
            poolId = pool.id,
            type = TransactionType.DEPOSIT,
            amount = request.amount,
            balanceBefore = balanceBefore,
            balanceAfter = pool.availableBalance,
            description = request.description ?: "Deposit"
        ))
        
        logger.info("Deposited ${request.amount} $currency into pool")
        return savedPool.toResponse()
    }
    
    // Get reservation by transfer ID
    fun getReservationByTransferId(transferId: UUID): ReservationResponse? {
        return reservationRepository.findByTransferId(transferId)?.toResponse()
    }
    
    // Get pool health
    fun getPoolHealth(): Map<String, PoolHealthInfo> {
        return poolRepository.findAll().associate { pool ->
            pool.currency to PoolHealthInfo(
                status = pool.status.name,
                availableBalance = pool.availableBalance,
                utilizationPercent = calculateUtilization(pool)
            )
        }
    }
    
    private fun createPool(currency: String): LiquidityPool {
        val pool = LiquidityPool(currency = currency)
        return poolRepository.save(pool)
    }
    
    private fun calculateUtilization(pool: LiquidityPool): BigDecimal {
        if (pool.totalBalance == BigDecimal.ZERO) return BigDecimal.ZERO
        return pool.reservedBalance
            .divide(pool.totalBalance, 4, RoundingMode.HALF_UP)
            .multiply(BigDecimal("100"))
    }
    
    private fun LiquidityPool.toResponse() = PoolResponse(
        id = id,
        currency = currency,
        totalBalance = totalBalance,
        availableBalance = availableBalance,
        reservedBalance = reservedBalance,
        status = status.name,
        utilizationPercent = calculateUtilization(this),
        updatedAt = updatedAt
    )
    
    private fun Reservation.toResponse() = ReservationResponse(
        id = id,
        transferId = transferId,
        currency = currency,
        amount = amount,
        status = status.name,
        expiresAt = expiresAt,
        createdAt = createdAt
    )
}

