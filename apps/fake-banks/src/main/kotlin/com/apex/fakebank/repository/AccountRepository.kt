package com.apex.fakebank.repository

import com.apex.fakebank.domain.CountryCode
import com.apex.fakebank.domain.FakeBankAccount
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Repository
interface AccountRepository : JpaRepository<FakeBankAccount, UUID> {
    // Use simple string comparison (VARCHAR columns, no enum casts)
    @Query(value = "SELECT * FROM fake_bank_accounts WHERE account_number = :accountNumber AND routing_number = :routingNumber AND country = :country", nativeQuery = true)
    fun findByAccountNumberAndRoutingNumberAndCountry(
        accountNumber: String,
        routingNumber: String,
        country: String
    ): FakeBankAccount?

    fun findByAccountNumber(accountNumber: String): FakeBankAccount?

    @Modifying
    @Transactional
    @Query("UPDATE FakeBankAccount a SET a.balanceCents = :newBalance WHERE a.accountNumber = :accountNumber")
    fun updateBalance(accountNumber: String, newBalance: Long): Int

    @Query(value = "SELECT * FROM fake_bank_accounts WHERE country = :country", nativeQuery = true)
    fun findByCountry(country: String): List<FakeBankAccount>
}