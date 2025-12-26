package com.apex.fakebank.service

import com.apex.fakebank.domain.AccountBehavior
import com.apex.fakebank.domain.CountryCode
import com.apex.fakebank.domain.CurrencyCode
import com.apex.fakebank.domain.FakeBankAccount
import com.apex.fakebank.domain.TransferType
import com.apex.fakebank.dto.*
import com.apex.fakebank.repository.AccountRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.cache.annotation.Cacheable
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.client.RestTemplate
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.random.Random

@Service
class BankService(
    private val accountRepository: AccountRepository,
    @Value("\${bank.name:Test Bank}") private val bankName: String,
    @Value("\${bank.type:US}") private val bankType: String,
    @Value("\${webhook.delay.ms:2000}") private val webhookDelayMs: Long
) {
    @Autowired
    private lateinit var redisTemplate: RedisTemplate<String, String>
    private val logger = LoggerFactory.getLogger(this::class.java)
    private val restTemplate = RestTemplate()

    fun getBankInfo(): BankInfoResponse {
        return BankInfoResponse(
            bankName = bankName,
            bankType = bankType,
            country = if (bankType == "US") "USA" else "Canada",
            currency = if (bankType == "US") "USD" else "CAD",
            capabilities = listOf("ach", "wire", "instant", "balance_check", "account_verification"),
            apiVersion = "1.0.0"
        )
    }

    fun listAccounts(): List<AccountSummary> {
        val accounts = accountRepository.findByCountry(bankType)
        return accounts.map { account ->
            AccountSummary(
                accountNumber = account.accountNumber,
                routingNumber = account.routingNumber,
                accountHolderName = account.accountHolderName,
                bankName = account.bankName ?: bankName,
                balance = account.getBalanceDecimal(),
                currency = if (bankType == "US") "USD" else "CAD",
                country = if (bankType == "US") "USA" else "Canada",
                status = account.accountStatus
            )
        }
    }

    suspend fun verifyAccount(request: AccountVerificationRequest): AccountVerificationResponse {
        val behavior = AccountBehavior.fromAccountNumber(request.accountNumber)
        simulateProcessingDelay(behavior)

        val account = accountRepository.findByAccountNumberAndRoutingNumberAndCountry(
            request.accountNumber,
            request.routingNumber,
            bankType
        )

        if (account == null || behavior == AccountBehavior.BLOCKED) {
            return AccountVerificationResponse(
                verified = false,
                error = "ACCOUNT_NOT_FOUND",
                message = "Account does not exist or is blocked"
            )
        }

        val nameMatch = if (request.accountName != null) {
            if (account.accountHolderName.equals(request.accountName, ignoreCase = true)) "exact" else "no_match"
        } else null

        return AccountVerificationResponse(
            verified = true,
            accountStatus = account.accountStatus,
            accountType = "checking",
            nameMatch = nameMatch,
            currency = if (bankType == "US") "USD" else "CAD",
            verificationId = UUID.randomUUID()
        )
    }

    suspend fun checkBalance(request: BalanceCheckRequest): BalanceResponse {
        val behavior = AccountBehavior.fromAccountNumber(request.accountNumber)
        simulateProcessingDelay(behavior)

        val account = accountRepository.findByAccountNumberAndRoutingNumberAndCountry(
            request.accountNumber,
            request.routingNumber,
            bankType
        ) ?: throw AccountNotFoundException("Account not found")

        val balance = account.getBalanceDecimal()
        val availableBalance = if (behavior == AccountBehavior.NSF) {
            BigDecimal("10.00")
        } else {
            balance
        }

        return BalanceResponse(
            accountNumber = request.accountNumber,
            currentBalance = balance,
            availableBalance = availableBalance,
            currency = if (bankType == "US") "USD" else "CAD",
            asOf = Instant.now()
        )
    }

    @Transactional
    suspend fun processTransfer(request: TransferRequest): TransferResponse {
        // Check idempotency
        request.idempotencyKey?.let { key ->
            val cached = redisTemplate.opsForValue().get("idempotency:$key")
            if (cached != null) {
                return TransferResponse.fromJson(cached)
            }
        }

        val behavior = AccountBehavior.fromAccountNumber(request.accountNumber)
        val transferId = UUID.randomUUID()

        val account = accountRepository.findByAccountNumberAndRoutingNumberAndCountry(
            request.accountNumber,
            request.routingNumber,
            bankType
        ) ?: return TransferResponse(
            transferId = transferId,
            status = "failed",
            failureReason = "Account not found"
        )

        // Determine transfer status
        var status = "pending"
        var failureReason: String? = null

        when {
            behavior == AccountBehavior.BLOCKED -> {
                status = "failed"
                failureReason = "account_blocked"
            }
            behavior == AccountBehavior.NSF && request.transferType == TransferType.DEBIT -> {
                status = "failed"
                failureReason = "insufficient_funds"
            }
            request.transferType == TransferType.DEBIT &&
                account.getBalanceDecimal() < request.amount -> {
                status = "failed"
                failureReason = "insufficient_funds"
            }
            behavior == AccountBehavior.RANDOM_RETURN && Random.nextDouble() > 0.5 -> {
                status = "failed"
                failureReason = "random_bank_rejection"
            }
        }

        // Update balance if successful
        if (status != "failed") {
            val amountCents = (request.amount.multiply(BigDecimal.valueOf(100))).toLong()
            val newBalanceCents = if (request.transferType == TransferType.DEBIT) {
                account.balanceCents - amountCents
            } else {
                account.balanceCents + amountCents
            }

            accountRepository.updateBalance(account.accountNumber, newBalanceCents)
            logger.info("Updated account ${account.accountNumber}: ${request.transferType} ${request.amount} ${request.currency}, new balance: ${newBalanceCents/100}")

            // Schedule webhook callback if provided
            request.webhookUrl?.let { url ->
                scheduleWebhook(url, transferId, request, behavior)
            }
        }

        val response = TransferResponse(
            transferId = transferId,
            status = status,
            transferType = request.transferType,
            amount = request.amount,
            currency = request.currency ?: if (bankType == "US") "USD" else "CAD",
            reference = request.reference,
            createdAt = Instant.now(),
            estimatedCompletion = if (behavior == AccountBehavior.SLOW) {
                Instant.now().plusSeconds(10)
            } else {
                Instant.now().plusSeconds(2)
            },
            failureReason = failureReason
        )

        // Cache for idempotency
        request.idempotencyKey?.let { key ->
            redisTemplate.opsForValue().set(
                "idempotency:$key",
                response.toJson(),
                Duration.ofDays(1)
            )
        }

        simulateProcessingDelay(behavior)
        return response
    }

    private suspend fun simulateProcessingDelay(behavior: AccountBehavior) {
        when (behavior) {
            AccountBehavior.SLOW -> delay(10000) // 10 seconds
            else -> delay(100) // 100ms
        }
    }

    private fun scheduleWebhook(
        url: String,
        transferId: UUID,
        request: TransferRequest,
        behavior: AccountBehavior
    ) {
        Thread {
            Thread.sleep(if (behavior == AccountBehavior.SLOW) 10000 else webhookDelayMs)

            try {
                val webhook = WebhookPayload(
                    transferId = transferId,
                    status = "completed",
                    transferType = request.transferType,
                    amount = request.amount,
                    currency = request.currency ?: if (bankType == "US") "USD" else "CAD",
                    reference = request.reference,
                    completedAt = Instant.now(),
                    bankReference = "$bankType-${transferId.toString().substring(0, 8)}"
                )

                restTemplate.postForObject(url, webhook, String::class.java)
                logger.info("Webhook delivered to $url")
            } catch (e: Exception) {
                logger.error("Webhook delivery failed: ${e.message}")
            }
        }.start()
    }

    @Cacheable("transfers")
    fun getTransferStatus(transferId: UUID): TransferStatusResponse {
        // In a real implementation, this would look up from database
        return TransferStatusResponse(
            transferId = transferId,
            status = "completed",
            transferType = TransferType.DEBIT,
            amount = BigDecimal("1000.00"),
            currency = if (bankType == "US") "USD" else "CAD",
            reference = "APEX-TRANSFER",
            createdAt = Instant.now().minusSeconds(60),
            completedAt = Instant.now(),
            bankReference = "$bankType-${transferId.toString().substring(0, 8)}"
        )
    }
}

class AccountNotFoundException(message: String) : RuntimeException(message)