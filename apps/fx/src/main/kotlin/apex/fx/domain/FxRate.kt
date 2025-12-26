package apex.fx.domain

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "fx_rates")
data class FxRate(
    @Id
    @Column(name = "id")
    val id: UUID = UUID.randomUUID(),

    @Enumerated(EnumType.STRING)
    @Column(name = "source_currency", nullable = false)
    val sourceCurrency: Currency,

    @Enumerated(EnumType.STRING)
    @Column(name = "target_currency", nullable = false)
    val targetCurrency: Currency,

    @Column(name = "rate", precision = 12, scale = 6, nullable = false)
    val rate: BigDecimal,

    @Column(name = "bid_rate", precision = 12, scale = 6)
    val bidRate: BigDecimal? = null,

    @Column(name = "ask_rate", precision = 12, scale = 6)
    val askRate: BigDecimal? = null,

    @Column(name = "spread_bps")
    val spreadBps: Int? = null,

    @Column(name = "source", nullable = false)
    val source: String = "internal",

    @Column(name = "valid_from", nullable = false)
    val validFrom: Instant = Instant.now(),

    @Column(name = "valid_until")
    val validUntil: Instant? = null,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant = Instant.now()
)

@Entity
@Table(name = "fx_quotes")
data class FxQuote(
    @Id
    @Column(name = "id")
    val id: UUID = UUID.randomUUID(),

    @Column(name = "quote_id", unique = true, nullable = false)
    val quoteId: String,

    @Enumerated(EnumType.STRING)
    @Column(name = "source_currency", nullable = false)
    val sourceCurrency: Currency,

    @Enumerated(EnumType.STRING)
    @Column(name = "target_currency", nullable = false)
    val targetCurrency: Currency,

    @Column(name = "source_amount", precision = 18, scale = 2, nullable = false)
    val sourceAmount: BigDecimal,

    @Column(name = "target_amount", precision = 18, scale = 2, nullable = false)
    val targetAmount: BigDecimal,

    @Column(name = "rate", precision = 12, scale = 6, nullable = false)
    val rate: BigDecimal,

    @Column(name = "fee_amount", precision = 18, scale = 2)
    val feeAmount: BigDecimal = BigDecimal.ZERO,

    @Column(name = "fee_currency")
    val feeCurrency: String? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    var status: QuoteStatus = QuoteStatus.ACTIVE,

    @Column(name = "transfer_id")
    var transferId: UUID? = null,

    @Column(name = "expires_at", nullable = false)
    val expiresAt: Instant,

    @Column(name = "accepted_at")
    var acceptedAt: Instant? = null,

    @Column(name = "created_at", nullable = false)
    val createdAt: Instant = Instant.now()
) {
    fun isExpired(): Boolean = Instant.now().isAfter(expiresAt)
    
    fun isValid(): Boolean = status == QuoteStatus.ACTIVE && !isExpired()
}

enum class QuoteStatus {
    ACTIVE, ACCEPTED, EXPIRED, CANCELLED
}

enum class Currency {
    USD, CAD, EUR, GBP, MXN, JPY
}

