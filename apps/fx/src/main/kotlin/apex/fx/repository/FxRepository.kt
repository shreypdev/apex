package apex.fx.repository

import apex.fx.domain.FxRate
import apex.fx.domain.FxQuote
import apex.fx.domain.Currency
import apex.fx.domain.QuoteStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.*

@Repository
interface FxRateRepository : JpaRepository<FxRate, UUID> {
    
    fun findBySourceCurrencyAndTargetCurrency(
        sourceCurrency: Currency,
        targetCurrency: Currency
    ): FxRate?
    
    @Query("SELECT r FROM FxRate r WHERE r.sourceCurrency = :source AND r.targetCurrency = :target AND (r.validUntil IS NULL OR r.validUntil > :now) ORDER BY r.createdAt DESC")
    fun findCurrentRate(source: Currency, target: Currency, now: Instant = Instant.now()): FxRate?
}

@Repository
interface FxQuoteRepository : JpaRepository<FxQuote, UUID> {
    
    fun findByQuoteId(quoteId: String): FxQuote?
    
    fun findByTransferId(transferId: UUID): FxQuote?
    
    fun findByStatus(status: QuoteStatus): List<FxQuote>
    
    @Query("SELECT q FROM FxQuote q WHERE q.status = 'ACTIVE' AND q.expiresAt < :now")
    fun findExpiredQuotes(now: Instant): List<FxQuote>
}
