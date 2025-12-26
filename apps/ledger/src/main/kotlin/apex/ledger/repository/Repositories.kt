package apex.ledger.repository

import apex.ledger.domain.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import jakarta.persistence.LockModeType
import java.util.*

@Repository
interface AccountRepository : JpaRepository<Account, UUID> {
    
    fun findByAccountNumber(accountNumber: String): Account?
    
    fun findByAccountNumberAndRoutingNumber(accountNumber: String, routingNumber: String): Account?
    
    fun findByStatus(status: AccountStatus): List<Account>
}

@Repository
interface BalanceRepository : JpaRepository<Balance, UUID> {
    
    fun findByAccountId(accountId: UUID): Balance?
    
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Balance b WHERE b.accountId = :accountId")
    fun findByAccountIdForUpdate(accountId: UUID): Balance?
    
    fun findByAccountIdAndCurrency(accountId: UUID, currency: String): Balance?
}

@Repository
interface LedgerEntryRepository : JpaRepository<LedgerEntry, UUID> {
    
    fun findByTransactionId(transactionId: UUID): List<LedgerEntry>
    
    fun findByAccountIdOrderByCreatedAtDesc(accountId: UUID): List<LedgerEntry>
    
    fun findByReferenceId(referenceId: String): List<LedgerEntry>
}

@Repository
interface TransactionRepository : JpaRepository<Transaction, UUID> {
    
    fun findByReferenceId(referenceId: String): Transaction?
    
    fun findByStatus(status: TransactionStatus): List<Transaction>
    
    fun findBySourceAccountIdOrDestinationAccountId(sourceId: UUID, destId: UUID): List<Transaction>
}

