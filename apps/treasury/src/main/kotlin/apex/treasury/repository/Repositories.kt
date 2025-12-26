package apex.treasury.repository

import apex.treasury.domain.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import jakarta.persistence.LockModeType
import java.time.Instant
import java.util.*

@Repository
interface LiquidityPoolRepository : JpaRepository<LiquidityPool, UUID> {
    
    fun findByCurrency(currency: String): LiquidityPool?
    
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM LiquidityPool p WHERE p.currency = :currency")
    fun findByCurrencyForUpdate(currency: String): LiquidityPool?
    
    fun findByStatus(status: PoolStatus): List<LiquidityPool>
    
    @Query("SELECT p FROM LiquidityPool p WHERE p.availableBalance < p.minBalance")
    fun findLowBalancePools(): List<LiquidityPool>
}

@Repository
interface ReservationRepository : JpaRepository<Reservation, UUID> {
    
    fun findByTransferId(transferId: UUID): Reservation?
    
    fun findByStatus(status: ReservationStatus): List<Reservation>
    
    @Query("SELECT r FROM Reservation r WHERE r.status = apex.treasury.domain.ReservationStatus.PENDING AND r.expiresAt < :now")
    fun findExpiredReservations(now: Instant): List<Reservation>
    
    fun findByCurrencyAndStatus(currency: String, status: ReservationStatus): List<Reservation>
}

@Repository
interface PoolTransactionRepository : JpaRepository<PoolTransaction, UUID> {
    
    fun findByPoolIdOrderByCreatedAtDesc(poolId: UUID): List<PoolTransaction>
    
    fun findByReferenceId(referenceId: UUID): List<PoolTransaction>
    
    @Query("SELECT t FROM PoolTransaction t WHERE t.poolId = :poolId AND t.createdAt >= :since ORDER BY t.createdAt DESC")
    fun findRecentTransactions(poolId: UUID, since: Instant): List<PoolTransaction>
}

