package com.apex.fakebank.controller

import com.apex.fakebank.dto.*
import com.apex.fakebank.service.BankService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import kotlinx.coroutines.runBlocking
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Fake Bank API", description = "Simulated bank endpoints for testing")
class BankController(
    private val bankService: BankService
) {

    @GetMapping("/health")
    fun health(): Map<String, Any> {
        return mapOf(
            "status" to "healthy",
            "bank" to bankService.getBankInfo().bankName,
            "type" to bankService.getBankInfo().bankType,
            "timestamp" to java.time.Instant.now()
        )
    }

    @GetMapping("/info")
    @Operation(summary = "Get bank information")
    fun getBankInfo(): ResponseEntity<BankInfoResponse> {
        return ResponseEntity.ok(bankService.getBankInfo())
    }

    @GetMapping("/accounts")
    @Operation(summary = "List all accounts (for testing)")
    fun listAccounts(): ResponseEntity<List<AccountSummary>> {
        return ResponseEntity.ok(bankService.listAccounts())
    }

    @PostMapping("/accounts/verify")
    @Operation(summary = "Verify account details")
    fun verifyAccount(
        @Valid @RequestBody request: AccountVerificationRequest
    ): ResponseEntity<AccountVerificationResponse> = runBlocking {
        val response = bankService.verifyAccount(request)
        if (response.verified) {
            ResponseEntity.ok(response)
        } else {
            ResponseEntity.status(404).body(response)
        }
    }

    @PostMapping("/accounts/balance")
    @Operation(summary = "Check account balance")
    fun checkBalance(
        @Valid @RequestBody request: BalanceCheckRequest
    ): ResponseEntity<BalanceResponse> = runBlocking {
        try {
            ResponseEntity.ok(bankService.checkBalance(request))
        } catch (e: Exception) {
            ResponseEntity.status(404).body(null)
        }
    }

    @PostMapping("/transfers")
    @Operation(summary = "Initiate a transfer")
    fun initiateTransfer(
        @Valid @RequestBody request: TransferRequest
    ): ResponseEntity<TransferResponse> = runBlocking {
        ResponseEntity.ok(bankService.processTransfer(request))
    }

    @GetMapping("/transfers/{transferId}")
    @Operation(summary = "Get transfer status")
    fun getTransferStatus(
        @PathVariable transferId: UUID
    ): ResponseEntity<TransferStatusResponse> {
        return ResponseEntity.ok(bankService.getTransferStatus(transferId))
    }

    @PostMapping("/transfers/{transferId}/cancel")
    @Operation(summary = "Cancel a transfer")
    fun cancelTransfer(
        @PathVariable transferId: UUID
    ): ResponseEntity<Map<String, Any>> {
        // Simulate cancellation logic
        val canCancel = Math.random() > 0.2 // 80% success rate

        return if (canCancel) {
            ResponseEntity.ok(mapOf(
                "transfer_id" to transferId,
                "status" to "cancelled",
                "cancelled_at" to java.time.Instant.now(),
                "refund_status" to "pending"
            ))
        } else {
            ResponseEntity.badRequest().body(mapOf(
                "error" to "CANNOT_CANCEL",
                "message" to "Transfer has already been processed and cannot be cancelled"
            ))
        }
    }

    @PostMapping("/webhooks/register")
    @Operation(summary = "Register webhook for events")
    fun registerWebhook(
        @Valid @RequestBody request: WebhookRegistrationRequest
    ): ResponseEntity<WebhookRegistrationResponse> {
        val webhookId = UUID.randomUUID()

        // In production, store webhook configuration
        return ResponseEntity.ok(WebhookRegistrationResponse(
            webhookId = webhookId,
            webhookUrl = request.url,
            events = request.events,
            status = "active",
            createdAt = java.time.Instant.now()
        ))
    }
}