package apex.ledger.domain

import jakarta.persistence.*
import org.springframework.data.annotation.CreatedDate
import org.springframework.data.annotation.LastModifiedDate
import org.springframework.data.jpa.domain.support.AuditingEntityListener
import java.math.BigDecimal
import java.time.Instant
import java.util.*

@Entity
@Table(name = "accounts")
@EntityListeners(AuditingEntityListener::class)
data class Account(
    @Id
    val id: UUID = UUID.randomUUID(),
    
    @Column(nullable = false, unique = true)
    val accountNumber: String,
    
    @Column(nullable = false)
    val routingNumber: String,
    
    @Column(nullable = false)
    val currency: String,
    
    @Column(nullable = false)
    val accountType: AccountType,
    
    @Column(nullable = false)
    val ownerName: String,
    
    @Column(nullable = false)
    var status: AccountStatus = AccountStatus.ACTIVE,
    
    @CreatedDate
    @Column(nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),
    
    @LastModifiedDate
    @Column(nullable = false)
    var updatedAt: Instant = Instant.now(),
    
    @Version
    var version: Long = 0
)

enum class AccountType {
    CHECKING, SAVINGS, SETTLEMENT, NOSTRO, VOSTRO
}

enum class AccountStatus {
    ACTIVE, SUSPENDED, CLOSED
}

@Entity
@Table(name = "balances")
@EntityListeners(AuditingEntityListener::class)
data class Balance(
    @Id
    val id: UUID = UUID.randomUUID(),
    
    @Column(nullable = false)
    val accountId: UUID,
    
    @Column(nullable = false)
    val currency: String,
    
    @Column(nullable = false, precision = 19, scale = 4)
    var available: BigDecimal = BigDecimal.ZERO,
    
    @Column(nullable = false, precision = 19, scale = 4)
    var pending: BigDecimal = BigDecimal.ZERO,
    
    @Column(nullable = false, precision = 19, scale = 4)
    var reserved: BigDecimal = BigDecimal.ZERO,
    
    @LastModifiedDate
    @Column(nullable = false)
    var updatedAt: Instant = Instant.now(),
    
    @Version
    var version: Long = 0
)

@Entity
@Table(name = "ledger_entries")
@EntityListeners(AuditingEntityListener::class)
data class LedgerEntry(
    @Id
    val id: UUID = UUID.randomUUID(),
    
    @Column(nullable = false)
    val transactionId: UUID,
    
    @Column(nullable = false)
    val accountId: UUID,
    
    @Column(nullable = false)
    val entryType: EntryType,
    
    @Column(nullable = false, precision = 19, scale = 4)
    val amount: BigDecimal,
    
    @Column(nullable = false)
    val currency: String,
    
    @Column(nullable = false, precision = 19, scale = 4)
    val balanceBefore: BigDecimal,
    
    @Column(nullable = false, precision = 19, scale = 4)
    val balanceAfter: BigDecimal,
    
    val description: String? = null,
    
    val referenceId: String? = null,
    
    @CreatedDate
    @Column(nullable = false, updatable = false)
    var createdAt: Instant = Instant.now()
)

enum class EntryType {
    DEBIT, CREDIT
}

@Entity
@Table(name = "transactions")
@EntityListeners(AuditingEntityListener::class)
data class Transaction(
    @Id
    val id: UUID = UUID.randomUUID(),
    
    @Column(nullable = false)
    val type: TransactionType,
    
    @Column(nullable = false)
    var status: TransactionStatus = TransactionStatus.PENDING,
    
    @Column(nullable = false, precision = 19, scale = 4)
    val amount: BigDecimal,
    
    @Column(nullable = false)
    val currency: String,
    
    val sourceAccountId: UUID? = null,
    
    val destinationAccountId: UUID? = null,
    
    val referenceId: String? = null,
    
    val description: String? = null,
    
    @CreatedDate
    @Column(nullable = false, updatable = false)
    var createdAt: Instant = Instant.now(),
    
    @LastModifiedDate
    @Column(nullable = false)
    var updatedAt: Instant = Instant.now()
)

enum class TransactionType {
    TRANSFER, DEPOSIT, WITHDRAWAL, ADJUSTMENT, REVERSAL
}

enum class TransactionStatus {
    PENDING, COMPLETED, FAILED, REVERSED
}

