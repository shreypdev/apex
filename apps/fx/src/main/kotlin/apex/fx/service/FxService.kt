package apex.fx.service

import apex.fx.domain.Currency
import apex.fx.domain.FxQuote
import apex.fx.domain.QuoteStatus
import apex.fx.dto.*
import apex.fx.repository.FxQuoteRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.util.*

@Service
class FxService(
    private val quoteRepository: FxQuoteRepository
) {
    private val logger = LoggerFactory.getLogger(FxService::class.java)
    
    companion object {
        const val QUOTE_VALIDITY_SECONDS = 300L // 5 minutes
        const val DEFAULT_SPREAD_BPS = 50 // 0.50% spread
        
        // Base rates (simulated - production would use real feeds)
        val BASE_RATES = mapOf(
            "USD_CAD" to BigDecimal("1.3500"),
            "CAD_USD" to BigDecimal("0.7407"),
            "USD_EUR" to BigDecimal("0.9200"),
            "EUR_USD" to BigDecimal("1.0870")
        )
    }
    
    // Get all rates
    fun getAllRates(): List<RateResponse> {
        return BASE_RATES.map { (pair, rate) ->
            val currencies = pair.split("_")
            RateResponse(
                sourceCurrency = currencies[0],
                targetCurrency = currencies[1],
                rate = rate,
                bidRate = rate.multiply(BigDecimal("0.9975")),
                askRate = rate.multiply(BigDecimal("1.0025")),
                spreadBps = DEFAULT_SPREAD_BPS,
                timestamp = Instant.now()
            )
        }
    }
    
    // Get rate for currency pair
    fun getRate(source: Currency, target: Currency): RateResponse {
        val pairKey = "${source}_${target}"
        val rate = BASE_RATES[pairKey] 
            ?: throw FxException("Unsupported currency pair: $source/$target")
        
        return RateResponse(
            sourceCurrency = source.name,
            targetCurrency = target.name,
            rate = rate,
            bidRate = rate.multiply(BigDecimal("0.9975")),
            askRate = rate.multiply(BigDecimal("1.0025")),
            spreadBps = DEFAULT_SPREAD_BPS,
            timestamp = Instant.now()
        )
    }
    
    // Update rate (for testing/admin)
    fun updateRate(request: UpdateRateRequest): RateResponse {
        // In production, this would update the database
        logger.info("Rate update requested: ${request.sourceCurrency}/${request.targetCurrency} = ${request.rate}")
        return RateResponse(
            sourceCurrency = request.sourceCurrency,
            targetCurrency = request.targetCurrency,
            rate = request.rate,
            bidRate = request.rate.multiply(BigDecimal("0.9975")),
            askRate = request.rate.multiply(BigDecimal("1.0025")),
            spreadBps = DEFAULT_SPREAD_BPS,
            timestamp = Instant.now()
        )
    }
    
    // Create a quote
    @Transactional
    fun createQuote(request: QuoteRequest): QuoteResponse {
        val pairKey = "${request.sourceCurrency}_${request.targetCurrency}"
        val baseRate = BASE_RATES[pairKey]
            ?: throw FxException("Unsupported currency pair: ${request.sourceCurrency}/${request.targetCurrency}")
        
        // Apply spread
        val askRate = baseRate.multiply(BigDecimal("1.0025"))
        val targetAmount = request.sourceAmount.multiply(askRate).setScale(2, RoundingMode.HALF_UP)
        
        val quote = FxQuote(
            quoteId = UUID.randomUUID().toString(),
            sourceCurrency = Currency.valueOf(request.sourceCurrency),
            targetCurrency = Currency.valueOf(request.targetCurrency),
            sourceAmount = request.sourceAmount,
            targetAmount = targetAmount,
            rate = askRate,
            expiresAt = Instant.now().plusSeconds(QUOTE_VALIDITY_SECONDS)
        )
        
        val saved = quoteRepository.save(quote)
        logger.info("Created quote ${saved.quoteId}: ${request.sourceAmount} ${request.sourceCurrency} -> $targetAmount ${request.targetCurrency}")
        
        return saved.toResponse()
    }
    
    // Get quote by ID
    fun getQuote(quoteId: String): QuoteResponse {
        val quote = quoteRepository.findByQuoteId(quoteId)
            ?: throw FxException("Quote not found: $quoteId")
        return quote.toResponse()
    }
    
    // Accept a quote (lock it for a transfer)
    @Transactional
    fun acceptQuote(request: AcceptQuoteRequest): AcceptQuoteResponse {
        val quote = quoteRepository.findByQuoteId(request.quoteId)
            ?: throw FxException("Quote not found: ${request.quoteId}")
        
        if (!quote.isValid()) {
            throw FxException("Quote is expired or invalid")
        }
        
        quote.status = QuoteStatus.ACCEPTED
        quote.transferId = request.transferId
        quote.acceptedAt = Instant.now()
        
        quoteRepository.save(quote)
        logger.info("Accepted quote ${quote.quoteId} for transfer ${request.transferId}")
        
        return AcceptQuoteResponse(
            quoteId = quote.quoteId,
            transferId = request.transferId,
            rate = quote.rate,
            sourceAmount = quote.sourceAmount,
            targetAmount = quote.targetAmount,
            acceptedAt = quote.acceptedAt!!
        )
    }
    
    // Simple convert (without quote)
    fun convert(request: ConvertRequest): ConvertResponse {
        val pairKey = "${request.sourceCurrency}_${request.targetCurrency}"
        val baseRate = BASE_RATES[pairKey]
            ?: throw FxException("Unsupported currency pair: ${request.sourceCurrency}/${request.targetCurrency}")
        
        val askRate = baseRate.multiply(BigDecimal("1.0025"))
        val targetAmount = request.sourceAmount.multiply(askRate).setScale(2, RoundingMode.HALF_UP)
        
        return ConvertResponse(
            sourceCurrency = request.sourceCurrency,
            targetCurrency = request.targetCurrency,
            sourceAmount = request.sourceAmount,
            targetAmount = targetAmount,
            rate = askRate,
            timestamp = Instant.now()
        )
    }
    
    private fun FxQuote.toResponse() = QuoteResponse(
        quoteId = quoteId,
        sourceCurrency = sourceCurrency.name,
        targetCurrency = targetCurrency.name,
        sourceAmount = sourceAmount,
        targetAmount = targetAmount,
        rate = rate,
        status = status.name,
        expiresAt = expiresAt,
        createdAt = createdAt
    )
}

class FxException(message: String) : RuntimeException(message)
