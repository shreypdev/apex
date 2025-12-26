package apex.fx.controller

import apex.fx.domain.Currency
import apex.fx.dto.*
import apex.fx.service.FxService
import apex.fx.service.FxException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.time.Instant

@RestController
@RequestMapping("/api/v1")
class FxController(
    private val fxService: FxService
) {

    @GetMapping("/health")
    fun health(): ResponseEntity<Map<String, Any>> {
        return ResponseEntity.ok(mapOf(
            "status" to "healthy",
            "service" to "fx-service",
            "timestamp" to Instant.now()
        ))
    }

    @GetMapping("/rates")
    fun getAllRates(): ResponseEntity<List<RateResponse>> {
        val rates = fxService.getAllRates()
        return ResponseEntity.ok(rates)
    }

    @GetMapping("/rates/{source}/{target}")
    fun getRate(
        @PathVariable source: String,
        @PathVariable target: String
    ): ResponseEntity<RateResponse> {
        return try {
            val rate = fxService.getRate(Currency.valueOf(source), Currency.valueOf(target))
            ResponseEntity.ok(rate)
        } catch (e: IllegalArgumentException) {
            ResponseEntity.badRequest().build()
        } catch (e: FxException) {
            ResponseEntity.notFound().build()
        }
    }

    @PostMapping("/rates")
    fun updateRate(@RequestBody request: UpdateRateRequest): ResponseEntity<RateResponse> {
        return try {
            val rate = fxService.updateRate(request)
            ResponseEntity.ok(rate)
        } catch (e: FxException) {
            ResponseEntity.badRequest().build()
        }
    }

    @PostMapping("/quotes")
    fun createQuote(@RequestBody request: QuoteRequest): ResponseEntity<QuoteResponse> {
        return try {
            val quote = fxService.createQuote(request)
            ResponseEntity.status(HttpStatus.CREATED).body(quote)
        } catch (e: FxException) {
            ResponseEntity.badRequest().build()
        }
    }

    @GetMapping("/quotes/{quoteId}")
    fun getQuote(@PathVariable quoteId: String): ResponseEntity<QuoteResponse> {
        return try {
            val quote = fxService.getQuote(quoteId)
            ResponseEntity.ok(quote)
        } catch (e: FxException) {
            ResponseEntity.notFound().build()
        }
    }

    @PostMapping("/quotes/accept")
    fun acceptQuote(@RequestBody request: AcceptQuoteRequest): ResponseEntity<AcceptQuoteResponse> {
        return try {
            val response = fxService.acceptQuote(request)
            ResponseEntity.ok(response)
        } catch (e: FxException) {
            ResponseEntity.unprocessableEntity().build()
        }
    }

    @PostMapping("/convert")
    fun convert(@RequestBody request: ConvertRequest): ResponseEntity<ConvertResponse> {
        return try {
            val response = fxService.convert(request)
            ResponseEntity.ok(response)
        } catch (e: FxException) {
            ResponseEntity.badRequest().build()
        }
    }
}
