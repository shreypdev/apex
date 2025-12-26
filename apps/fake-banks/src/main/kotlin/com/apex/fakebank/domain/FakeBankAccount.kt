package com.apex.fakebank.domain

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "fake_bank_accounts")
data class FakeBankAccount(
    @Id
    @Column(name = "id")
    val id: UUID = UUID.randomUUID(),

    @Column(name = "account_number", unique = true, nullable = false)
    val accountNumber: String,

    @Column(name = "routing_number", nullable = false)
    val routingNumber: String,

    @Column(name = "account_holder_name", nullable = false)
    val accountHolderName: String,

    @Column(name = "balance_cents", nullable = false)
    var balanceCents: Long = 0,

    @Column(name = "currency", nullable = false, length = 3)
    @Enumerated(EnumType.STRING)
    val currency: CurrencyCode,

    @Column(name = "country", nullable = false, length = 3)
    @Enumerated(EnumType.STRING)
    val country: CountryCode,

    @Column(name = "bank_name")
    val bankName: String? = null,

    @Column(name = "account_status", nullable = false)
    val accountStatus: String = "active",

    @Column(name = "behavior", nullable = false)
    val behavior: String = "normal",

    @Column(name = "return_probability", nullable = false)
    val returnProbability: BigDecimal = BigDecimal.ZERO,

    @Column(name = "processing_delay_ms", nullable = false)
    val processingDelayMs: Int = 0,

    @Column(name = "created_at")
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at")
    var updatedAt: Instant = Instant.now()
) {
    fun getBalanceDecimal(): BigDecimal = BigDecimal.valueOf(balanceCents).divide(BigDecimal.valueOf(100))

    fun updateBalance(amountCents: Long) {
        this.balanceCents += amountCents
        this.updatedAt = Instant.now()
    }
}

enum class AccountBehavior {
    NORMAL,
    NSF,
    SLOW,
    RANDOM_RETURN,
    BLOCKED;

    companion object {
        fun fromAccountNumber(accountNumber: String): AccountBehavior {
            return when {
                accountNumber.startsWith("99999900") -> NSF
                accountNumber.startsWith("99999901") -> SLOW
                accountNumber.startsWith("99999902") -> RANDOM_RETURN
                accountNumber.startsWith("99999903") -> BLOCKED
                else -> NORMAL
            }
        }
    }
}

enum class TransferType {
    DEBIT,
    CREDIT
}

enum class CountryCode {
    US,
    CA,
    GB,
    EU
}

enum class CurrencyCode {
    USD,
    CAD,
    GBP,
    EUR
}