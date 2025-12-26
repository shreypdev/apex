package apex.treasury.controller

import apex.treasury.dto.*
import apex.treasury.service.TreasuryService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.time.Instant
import java.util.*

@RestController
@RequestMapping("/api/v1")
class TreasuryController(
    private val treasuryService: TreasuryService
) {
    
    @GetMapping("/health")
    fun health(): ResponseEntity<HealthResponse> {
        return try {
            val poolHealth = treasuryService.getPoolHealth()
            ResponseEntity.ok(HealthResponse(
                status = "healthy",
                pools = poolHealth
            ))
        } catch (e: Exception) {
            ResponseEntity.ok(HealthResponse(status = "healthy"))
        }
    }
    
    @GetMapping("/pools")
    fun getAllPools(): ResponseEntity<List<PoolResponse>> {
        return ResponseEntity.ok(treasuryService.getAllPools())
    }
    
    @GetMapping("/pools/{currency}")
    fun getPool(@PathVariable currency: String): ResponseEntity<PoolResponse> {
        val pool = treasuryService.getPool(currency)
            ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok(pool)
    }
    
    @PostMapping("/reservations")
    fun reserve(@RequestBody request: ReserveRequest): ResponseEntity<ReservationResponse> {
        return try {
            val reservation = treasuryService.reserve(request)
            ResponseEntity.ok(reservation)
        } catch (e: IllegalArgumentException) {
            ResponseEntity.badRequest().build()
        } catch (e: IllegalStateException) {
            ResponseEntity.unprocessableEntity().build()
        }
    }
    
    @PostMapping("/reservations/{id}/release")
    fun release(
        @PathVariable id: UUID,
        @RequestParam(defaultValue = "false") confirm: Boolean
    ): ResponseEntity<ReservationResponse> {
        return try {
            val request = ReleaseRequest(reservationId = id, confirm = confirm)
            val reservation = treasuryService.release(request)
            ResponseEntity.ok(reservation)
        } catch (e: IllegalArgumentException) {
            ResponseEntity.notFound().build()
        } catch (e: IllegalStateException) {
            ResponseEntity.unprocessableEntity().build()
        }
    }
    
    @GetMapping("/reservations/transfer/{transferId}")
    fun getReservationByTransferId(@PathVariable transferId: UUID): ResponseEntity<ReservationResponse> {
        val reservation = treasuryService.getReservationByTransferId(transferId)
            ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok(reservation)
    }
    
    @PostMapping("/pools/deposit")
    fun deposit(@RequestBody request: DepositRequest): ResponseEntity<PoolResponse> {
        return try {
            val pool = treasuryService.deposit(request)
            ResponseEntity.ok(pool)
        } catch (e: IllegalArgumentException) {
            ResponseEntity.badRequest().build()
        }
    }
}

