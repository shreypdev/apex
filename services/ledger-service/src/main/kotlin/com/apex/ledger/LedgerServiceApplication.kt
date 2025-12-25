package com.apex.ledger

import com.apex.ledger.domain.*
import com.apex.ledger.repository.LedgerEntryRepository
import com.apex.ledger.repository.AccountRepository
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*
import org.springframework.http.ResponseEntity
import jakarta.persistence.*
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

@SpringBootApplication
class LedgerServiceApplication

fun main(args: Array<String>) {
    runApplication<LedgerServiceApplication>(*args)
}

// Domain Models
@Entity
@Table(name = "ledger_accounts")
data class LedgerAccount(
    @Id
    val accountId: UUID = UUID.randomUUID(),

    @Column(unique = true, nullable = false)
    val accountNumber: String,

    @Enumerated(EnumType.STRING)
    val accountType: AccountType,

    @Column(nullable = false)
    val currency: String,

    @Column(precision = 19, scale = 4)
    var balance: BigDecimal = BigDecimal.ZERO,

    @Column(nullable = false)
    val participantId: UUID,

    val description: String? = null,

    @Column(nullable = false)
    val createdAt: Instant = Instant.now(),

    var updatedAt: Instant = Instant.now()
)

enum class AccountType {
    ASSET, LIABILITY, EQUITY, REVENUE, EXPENSE
}

@Entity
@Table(name = "ledger_entries")
data class LedgerEntry(
    @Id
    val entryId: UUID = UUID.randomUUID(),

    @Column(nullable = false)
    val transactionId: UUID,

    @ManyToOne
    @JoinColumn(name = "account_id")
    val account: LedgerAccount,

    @Enumerated(EnumType.STRING)
    val entryType: EntryType,

    @Column(precision = 19, scale = 4, nullable = false)
    val amount: BigDecimal,

    @Column(nullable = false)
    val currency: String,

    val reference: String,
    val description: String? = null,

    @Column(nullable = false)
    val createdAt: Instant = Instant.now(),

    @Column(nullable = false)
    val checksum: String,

    @Column(name = "previous_checksum")
    val previousChecksum: String? = null
)

enum class EntryType {
    DEBIT, CREDIT
}

// Repositories
@Repository
interface AccountRepository : JpaRepository<LedgerAccount, UUID> {
    fun findByAccountNumber(accountNumber: String): LedgerAccount?
    fun findByParticipantId(participantId: UUID): List<LedgerAccount>
}

@Repository
interface LedgerEntryRepository : JpaRepository<LedgerEntry, UUID> {
    fun findByTransactionId(transactionId: UUID): List<LedgerEntry>
    fun findTopByOrderByCreatedAtDesc(): LedgerEntry?
}

// Service
@Service
class LedgerService(
    private val accountRepository: AccountRepository,
    private val entryRepository: LedgerEntryRepository
) {
    @Transactional
    fun createDoubleEntry(
        transactionId: UUID,
        debitAccount: String,
        creditAccount: String,
        amount: BigDecimal,
        currency: String,
        reference: String,
        description: String? = null
    ): Pair<LedgerEntry, LedgerEntry> {
        val debitAcc = accountRepository.findByAccountNumber(debitAccount)
            ?: throw IllegalArgumentException("Debit account not found")
        val creditAcc = accountRepository.findByAccountNumber(creditAccount)
            ?: throw IllegalArgumentException("Credit account not found")

        // Get previous checksum for chain integrity
        val previousEntry = entryRepository.findTopByOrderByCreatedAtDesc()
        val previousChecksum = previousEntry?.checksum

        // Create debit entry
        val debitEntry = LedgerEntry(
            transactionId = transactionId,
            account = debitAcc,
            entryType = EntryType.DEBIT,
            amount = amount,
            currency = currency,
            reference = reference,
            description = description,
            checksum = "",
            previousChecksum = previousChecksum
        )

        val debitChecksum = calculateChecksum(debitEntry)
        val finalDebitEntry = debitEntry.copy(checksum = debitChecksum)

        // Create credit entry
        val creditEntry = LedgerEntry(
            transactionId = transactionId,
            account = creditAcc,
            entryType = EntryType.CREDIT,
            amount = amount,
            currency = currency,
            reference = reference,
            description = description,
            checksum = "",
            previousChecksum = debitChecksum
        )

        val creditChecksum = calculateChecksum(creditEntry)
        val finalCreditEntry = creditEntry.copy(checksum = creditChecksum)

        // Update account balances
        when (debitAcc.accountType) {
            AccountType.ASSET, AccountType.EXPENSE -> debitAcc.balance = debitAcc.balance.add(amount)
            else -> debitAcc.balance = debitAcc.balance.subtract(amount)
        }

        when (creditAcc.accountType) {
            AccountType.LIABILITY, AccountType.EQUITY, AccountType.REVENUE ->
                creditAcc.balance = creditAcc.balance.add(amount)
            else -> creditAcc.balance = creditAcc.balance.subtract(amount)
        }

        // Save everything
        accountRepository.save(debitAcc)
        accountRepository.save(creditAcc)
        val savedDebit = entryRepository.save(finalDebitEntry)
        val savedCredit = entryRepository.save(finalCreditEntry)

        return Pair(savedDebit, savedCredit)
    }

    private fun calculateChecksum(entry: LedgerEntry): String {
        val data = "${entry.transactionId}${entry.account.accountId}${entry.entryType}" +
                   "${entry.amount}${entry.currency}${entry.createdAt}${entry.previousChecksum}"
        return MessageDigest.getInstance("SHA-256")
            .digest(data.toByteArray())
            .fold("") { str, it -> str + "%02x".format(it) }
    }

    fun verifyLedgerIntegrity(): Boolean {
        val entries = entryRepository.findAll().sortedBy { it.createdAt }
        var previousChecksum: String? = null

        for (entry in entries) {
            if (entry.previousChecksum != previousChecksum) {
                return false
            }
            val calculatedChecksum = calculateChecksum(entry)
            if (calculatedChecksum != entry.checksum) {
                return false
            }
            previousChecksum = entry.checksum
        }
        return true
    }
}

// Controller
@RestController
@RequestMapping("/api/v1/ledger")
class LedgerController(private val ledgerService: LedgerService) {

    @PostMapping("/entries")
    fun createEntry(@RequestBody request: CreateEntryRequest): ResponseEntity<EntryResponse> {
        val (debit, credit) = ledgerService.createDoubleEntry(
            transactionId = request.transactionId,
            debitAccount = request.debitAccount,
            creditAccount = request.creditAccount,
            amount = request.amount,
            currency = request.currency,
            reference = request.reference,
            description = request.description
        )

        return ResponseEntity.ok(EntryResponse(
            transactionId = request.transactionId,
            debitEntryId = debit.entryId,
            creditEntryId = credit.entryId,
            status = "RECORDED"
        ))
    }

    @GetMapping("/verify")
    fun verifyIntegrity(): ResponseEntity<Map<String, Any>> {
        val isValid = ledgerService.verifyLedgerIntegrity()
        return ResponseEntity.ok(mapOf(
            "valid" to isValid,
            "timestamp" to Instant.now()
        ))
    }
}

// DTOs
data class CreateEntryRequest(
    val transactionId: UUID,
    val debitAccount: String,
    val creditAccount: String,
    val amount: BigDecimal,
    val currency: String,
    val reference: String,
    val description: String? = null
)

data class EntryResponse(
    val transactionId: UUID,
    val debitEntryId: UUID,
    val creditEntryId: UUID,
    val status: String
)