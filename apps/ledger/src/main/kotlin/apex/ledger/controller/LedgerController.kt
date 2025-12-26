package apex.ledger.controller

import apex.ledger.dto.*
import apex.ledger.service.LedgerService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.time.Instant
import java.util.*

@RestController
@RequestMapping("/api/v1")
class LedgerController(
    private val ledgerService: LedgerService
) {
    
    @GetMapping("/health")
    fun health(): ResponseEntity<HealthResponse> {
        return ResponseEntity.ok(HealthResponse(status = "healthy"))
    }
    
    // Account endpoints
    @PostMapping("/accounts")
    fun createAccount(@RequestBody request: CreateAccountRequest): ResponseEntity<AccountResponse> {
        return try {
            val account = ledgerService.createAccount(request)
            ResponseEntity.ok(account)
        } catch (e: IllegalArgumentException) {
            ResponseEntity.badRequest().build()
        }
    }
    
    @GetMapping("/accounts/{id}")
    fun getAccount(@PathVariable id: UUID): ResponseEntity<AccountResponse> {
        val account = ledgerService.getAccount(id)
            ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok(account)
    }
    
    @GetMapping("/accounts/number/{accountNumber}")
    fun getAccountByNumber(@PathVariable accountNumber: String): ResponseEntity<AccountResponse> {
        val account = ledgerService.getAccountByNumber(accountNumber)
            ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok(account)
    }
    
    // Balance endpoints
    @GetMapping("/accounts/{id}/balance")
    fun getBalance(@PathVariable id: UUID): ResponseEntity<BalanceResponse> {
        val balance = ledgerService.getBalance(id)
            ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok(balance)
    }
    
    // Transaction endpoints
    @PostMapping("/transfers")
    fun transfer(@RequestBody request: TransferRequest): ResponseEntity<TransactionResponse> {
        return try {
            val transaction = ledgerService.transfer(request)
            ResponseEntity.ok(transaction)
        } catch (e: IllegalArgumentException) {
            ResponseEntity.badRequest().build()
        } catch (e: IllegalStateException) {
            ResponseEntity.unprocessableEntity().build()
        }
    }
    
    @PostMapping("/adjustments")
    fun adjust(@RequestBody request: AdjustmentRequest): ResponseEntity<TransactionResponse> {
        return try {
            val transaction = ledgerService.adjust(request)
            ResponseEntity.ok(transaction)
        } catch (e: IllegalArgumentException) {
            ResponseEntity.badRequest().build()
        } catch (e: IllegalStateException) {
            ResponseEntity.unprocessableEntity().build()
        }
    }
    
    @GetMapping("/transactions/{id}")
    fun getTransaction(@PathVariable id: UUID): ResponseEntity<TransactionResponse> {
        val transaction = ledgerService.getTransaction(id)
            ?: return ResponseEntity.notFound().build()
        return ResponseEntity.ok(transaction)
    }
    
    // Ledger entry endpoints
    @GetMapping("/accounts/{id}/entries")
    fun getEntries(@PathVariable id: UUID): ResponseEntity<List<LedgerEntryResponse>> {
        val entries = ledgerService.getEntriesForAccount(id)
        return ResponseEntity.ok(entries)
    }
}

