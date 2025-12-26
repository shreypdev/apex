package apex.treasury.domain

import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.math.BigDecimal
import java.time.Instant
import java.util.*

@Entity
@Table(name = "liquidity_pools")
@EntityListeners(AuditingEntityListener::class)
data class LiquidityPool(
    @Id
    val id: UUID = UUID.randomUUID(),
    
    @Column(nullable = false, unique = true)
    val currency: String,
    
    @Column(nullable = false, precision = 19, scale = 4)
    var totalBalance: BigDecimal = BigDecimal.ZERO,
    
    @Column(nullable = false, precision = 19, scale = 4)
    var availableBalance: BigDecimal = BigDecimal.ZERO,
    
    @Column(nullable = false, precision = 19, scale = 4)
    var reservedBalance: BigDecimal = BigDecimal.ZERO,
    
    @Column(nullable = false, precision = 19, scale = 4)
    var minBalance: BigDecimal = BigDecimal.ZERO,
    
    @Column(nullable = false, precision = 19, scale = 4)
    var maxBalance: BigDecimal = BigDecimal("10000000"),
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: PoolStatus = PoolStatus.ACTIVE,
    
    @CreatedDate
    @Column(nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),
    
    @LastModifiedDate
    @Column(nullable = false)
    var updatedAt: Instant = Instant.now(),
    
    @Version
    var version: Long = 0
)

enum class PoolStatus {
    ACTIVE, SUSPENDED, DEPLETED, REBALANCING
}

@Entity
@Table(name = "reservations")
@EntityListeners(AuditingEntityListener::class)
data class Reservation(
    @Id
    val id: UUID = UUID.randomUUID(),
    
    @Column(nullable = false)
    val transferId: UUID,
    
    @Column(nullable = false)
    val currency: String,
    
    @Column(nullable = false, precision = 19, scale = 4)
    val amount: BigDecimal,
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: ReservationStatus = ReservationStatus.PENDING,
    
    @Column(nullable = false)
    val expiresAt: Instant,
    
    @CreatedDate
    @Column(nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),
    
    @LastModifiedDate
    @Column(nullable = false)
    var updatedAt: Instant = Instant.now()
)

enum class ReservationStatus {
    PENDING, CONFIRMED, RELEASED, EXPIRED
}

@Entity
@Table(name = "pool_transactions")
@EntityListeners(AuditingEntityListener::class)
data class PoolTransaction(
    @Id
    val id: UUID = UUID.randomUUID(),
    
    @Column(nullable = false)
    val poolId: UUID,
    
    @Column(nullable = false)
    val type: TransactionType,
    
    @Column(nullable = false, precision = 19, scale = 4)
    val amount: BigDecimal,
    
    @Column(nullable = false, precision = 19, scale = 4)
    val balanceBefore: BigDecimal,
    
    @Column(nullable = false, precision = 19, scale = 4)
    val balanceAfter: BigDecimal,
    
    val referenceId: UUID? = null,
    
    val description: String? = null,
    
    @CreatedDate
    @Column(nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
)

enum class TransactionType {
    DEPOSIT, WITHDRAWAL, RESERVE, RELEASE, REBALANCE
}

