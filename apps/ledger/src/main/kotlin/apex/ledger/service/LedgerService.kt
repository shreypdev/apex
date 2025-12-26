package apex.ledger.service

import apex.ledger.domain.*
import apex.ledger.dto.*
import apex.ledger.repository.*
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.util.*

@Service
class LedgerService(
    private val accountRepository: AccountRepository,
    private val balanceRepository: BalanceRepository,
    private val entryRepository: LedgerEntryRepository,
    private val transactionRepository: TransactionRepository
) {
    private val logger = LoggerFactory.getLogger(LedgerService::class.java)
    
    // Account operations
    @Transactional
    fun createAccount(request: CreateAccountRequest): AccountResponse {
        val account = Account(
            accountNumber = request.accountNumber,
            routingNumber = request.routingNumber,
            currency = request.currency.uppercase(),
            accountType = AccountType.valueOf(request.accountType.uppercase()),
            ownerName = request.ownerName
        )
        
        val savedAccount = accountRepository.save(account)
        
        // Create initial balance
        val balance = Balance(
            accountId = savedAccount.id,
            currency = request.currency.uppercase(),
            available = request.initialBalance
        )
        balanceRepository.save(balance)
        
        logger.info("Created account ${savedAccount.accountNumber} for ${savedAccount.ownerName}")
        return savedAccount.toResponse()
    }
    
    fun getAccount(accountId: UUID): AccountResponse? {
        return accountRepository.findById(accountId).orElse(null)?.toResponse()
    }
    
    fun getAccountByNumber(accountNumber: String): AccountResponse? {
        return accountRepository.findByAccountNumber(accountNumber)?.toResponse()
    }
    
    // Balance operations
    fun getBalance(accountId: UUID): BalanceResponse? {
        return balanceRepository.findByAccountId(accountId)?.toResponse()
    }
    
    @Transactional
    fun transfer(request: TransferRequest): TransactionResponse {
        // Create transaction record
        val transaction = Transaction(
            type = TransactionType.TRANSFER,
            amount = request.amount,
            currency = request.currency.uppercase(),
            sourceAccountId = request.sourceAccountId,
            destinationAccountId = request.destinationAccountId,
            referenceId = request.referenceId,
            description = request.description
        )
        val savedTx = transactionRepository.save(transaction)
        
        try {
            // Debit source
            val sourceBalance = balanceRepository.findByAccountIdForUpdate(request.sourceAccountId)
                ?: throw IllegalArgumentException("Source account balance not found")
            
            if (sourceBalance.available < request.amount) {
                throw IllegalStateException("Insufficient funds. Available: ${sourceBalance.available}, Requested: ${request.amount}")
            }
            
            val sourceBalanceBefore = sourceBalance.available
            sourceBalance.available = sourceBalance.available.subtract(request.amount)
            balanceRepository.save(sourceBalance)
            
            entryRepository.save(LedgerEntry(
                transactionId = savedTx.id,
                accountId = request.sourceAccountId,
                entryType = EntryType.DEBIT,
                amount = request.amount,
                currency = request.currency.uppercase(),
                balanceBefore = sourceBalanceBefore,
                balanceAfter = sourceBalance.available,
                description = request.description,
                referenceId = request.referenceId
            ))
            
            // Credit destination
            val destBalance = balanceRepository.findByAccountIdForUpdate(request.destinationAccountId)
                ?: throw IllegalArgumentException("Destination account balance not found")
            
            val destBalanceBefore = destBalance.available
            destBalance.available = destBalance.available.add(request.amount)
            balanceRepository.save(destBalance)
            
            entryRepository.save(LedgerEntry(
                transactionId = savedTx.id,
                accountId = request.destinationAccountId,
                entryType = EntryType.CREDIT,
                amount = request.amount,
                currency = request.currency.uppercase(),
                balanceBefore = destBalanceBefore,
                balanceAfter = destBalance.available,
                description = request.description,
                referenceId = request.referenceId
            ))
            
            // Complete transaction
            savedTx.status = TransactionStatus.COMPLETED
            val completedTx = transactionRepository.save(savedTx)
            
            logger.info("Transfer completed: ${request.amount} ${request.currency} from ${request.sourceAccountId} to ${request.destinationAccountId}")
            return completedTx.toResponse()
            
        } catch (e: Exception) {
            savedTx.status = TransactionStatus.FAILED
            transactionRepository.save(savedTx)
            throw e
        }
    }
    
    @Transactional
    fun adjust(request: AdjustmentRequest): TransactionResponse {
        val entryType = EntryType.valueOf(request.type.uppercase())
        
        val transaction = Transaction(
            type = TransactionType.ADJUSTMENT,
            amount = request.amount,
            currency = request.currency.uppercase(),
            sourceAccountId = if (entryType == EntryType.DEBIT) request.accountId else null,
            destinationAccountId = if (entryType == EntryType.CREDIT) request.accountId else null,
            referenceId = request.referenceId,
            description = request.description
        )
        val savedTx = transactionRepository.save(transaction)
        
        val balance = balanceRepository.findByAccountIdForUpdate(request.accountId)
            ?: throw IllegalArgumentException("Account balance not found")
        
        val balanceBefore = balance.available
        
        when (entryType) {
            EntryType.CREDIT -> balance.available = balance.available.add(request.amount)
            EntryType.DEBIT -> {
                if (balance.available < request.amount) {
                    throw IllegalStateException("Insufficient funds for debit adjustment")
                }
                balance.available = balance.available.subtract(request.amount)
            }
        }
        
        balanceRepository.save(balance)
        
        entryRepository.save(LedgerEntry(
            transactionId = savedTx.id,
            accountId = request.accountId,
            entryType = entryType,
            amount = request.amount,
            currency = request.currency.uppercase(),
            balanceBefore = balanceBefore,
            balanceAfter = balance.available,
            description = request.description,
            referenceId = request.referenceId
        ))
        
        savedTx.status = TransactionStatus.COMPLETED
        val completedTx = transactionRepository.save(savedTx)
        
        logger.info("Adjustment completed: ${request.type} ${request.amount} ${request.currency} on account ${request.accountId}")
        return completedTx.toResponse()
    }
    
    fun getTransaction(transactionId: UUID): TransactionResponse? {
        return transactionRepository.findById(transactionId).orElse(null)?.toResponse()
    }
    
    fun getEntriesForAccount(accountId: UUID): List<LedgerEntryResponse> {
        return entryRepository.findByAccountIdOrderByCreatedAtDesc(accountId).map { it.toResponse() }
    }
    
    // Extension functions
    private fun Account.toResponse() = AccountResponse(
        id = id,
        accountNumber = accountNumber,
        routingNumber = routingNumber,
        currency = currency,
        accountType = accountType.name,
        ownerName = ownerName,
        status = status.name,
        createdAt = createdAt
    )
    
    private fun Balance.toResponse() = BalanceResponse(
        accountId = accountId,
        currency = currency,
        available = available,
        pending = pending,
        reserved = reserved,
        total = available.add(pending).add(reserved),
        updatedAt = updatedAt
    )
    
    private fun Transaction.toResponse() = TransactionResponse(
        id = id,
        type = type.name,
        status = status.name,
        amount = amount,
        currency = currency,
        sourceAccountId = sourceAccountId,
        destinationAccountId = destinationAccountId,
        referenceId = referenceId,
        description = description,
        createdAt = createdAt
    )
    
    private fun LedgerEntry.toResponse() = LedgerEntryResponse(
        id = id,
        transactionId = transactionId,
        accountId = accountId,
        entryType = entryType.name,
        amount = amount,
        currency = currency,
        balanceBefore = balanceBefore,
        balanceAfter = balanceAfter,
        description = description,
        createdAt = createdAt
    )
}

