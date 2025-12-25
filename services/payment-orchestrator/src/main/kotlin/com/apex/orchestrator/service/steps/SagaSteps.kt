package com.apex.orchestrator.service.steps

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import com.apex.orchestrator.domain.models.Transfer
import com.apex.orchestrator.service.TransferError
import kotlinx.coroutines.delay
import org.slf4j.LoggerFactory
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.client.RestTemplate
import java.math.BigDecimal
import java.util.UUID

interface SagaStep {
    suspend fun execute(transfer: Transfer): Either<TransferError, Unit>
    suspend fun compensate(transfer: Transfer)
}

@Service
class ComplianceCheckStep(
    private val restTemplate: RestTemplate = RestTemplate()
) : SagaStep {
    private val logger = LoggerFactory.getLogger(this::class.java)

    override suspend fun execute(transfer: Transfer): Either<TransferError, Unit> {
        logger.info("Executing compliance check for transfer: ${transfer.transferId}")

        // Simulate compliance check
        delay(100)

        // Check for high-risk patterns
        if (transfer.sourceAmount > BigDecimal("50000")) {
            logger.info("Large transfer detected, performing enhanced due diligence")
            delay(500)
        }

        // Random compliance failure for testing (1% chance)
        if (Math.random() < 0.01) {
            return TransferError.ComplianceError("Compliance check failed: Sanctions match detected").left()
        }

        logger.info("Compliance check passed for transfer: ${transfer.transferId}")
        return Unit.right()
    }

    override suspend fun compensate(transfer: Transfer) {
        // No compensation needed for compliance check
    }
}

@Service
class LiquidityCheckStep : SagaStep {
    private val logger = LoggerFactory.getLogger(this::class.java)

    override suspend fun execute(transfer: Transfer): Either<TransferError, Unit> {
        logger.info("Checking liquidity for transfer: ${transfer.transferId}")

        // Simulate liquidity check against treasury service
        val requiredLiquidity = transfer.destinationAmount ?: transfer.sourceAmount

        // Mock liquidity pool balance (in production, would call Treasury Service)
        val availableLiquidity = BigDecimal("10000000")

        if (requiredLiquidity > availableLiquidity) {
            return TransferError.InsufficientFundsError(
                "Insufficient liquidity in ${transfer.destinationCurrency} pool"
            ).left()
        }

        logger.info("Liquidity check passed for transfer: ${transfer.transferId}")
        return Unit.right()
    }

    override suspend fun compensate(transfer: Transfer) {
        // No compensation needed for liquidity check
    }
}

@Service
class SourceDebitStep(
    private val restTemplate: RestTemplate = RestTemplate()
) : SagaStep {
    private val logger = LoggerFactory.getLogger(this::class.java)

    override suspend fun execute(transfer: Transfer): Either<TransferError, Unit> {
        logger.info("Debiting source account for transfer: ${transfer.transferId}")

        val bankUrl = if (transfer.sourceAccount.routingNumber.startsWith("021")) {
            "http://localhost:8181" // US Bank
        } else {
            "http://localhost:8182" // CA Bank
        }

        try {
            val request = mapOf(
                "transfer_type" to "debit",
                "routing_number" to transfer.sourceAccount.routingNumber,
                "account_number" to transfer.sourceAccount.accountNumber,
                "amount" to transfer.sourceAmount.toString(),
                "currency" to transfer.sourceCurrency,
                "reference" to transfer.reference,
                "idempotency_key" to "debit-${transfer.transferId}"
            )

            val headers = HttpHeaders()
            headers.contentType = MediaType.APPLICATION_JSON

            val response = restTemplate.postForObject(
                "$bankUrl/api/v1/transfers",
                HttpEntity(request, headers),
                Map::class.java
            )

            if (response?.get("status") == "failed") {
                return TransferError.BankError(
                    "Source debit failed: ${response["failure_reason"]}"
                ).left()
            }

            logger.info("Source debit successful for transfer: ${transfer.transferId}")
            return Unit.right()

        } catch (e: Exception) {
            logger.error("Error debiting source account", e)
            return TransferError.BankError("Failed to debit source account: ${e.message}").left()
        }
    }

    override suspend fun compensate(transfer: Transfer) {
        logger.info("Compensating source debit for transfer: ${transfer.transferId}")

        val bankUrl = if (transfer.sourceAccount.routingNumber.startsWith("021")) {
            "http://localhost:8181"
        } else {
            "http://localhost:8182"
        }

        try {
            val request = mapOf(
                "transfer_type" to "credit",
                "routing_number" to transfer.sourceAccount.routingNumber,
                "account_number" to transfer.sourceAccount.accountNumber,
                "amount" to transfer.sourceAmount.toString(),
                "currency" to transfer.sourceCurrency,
                "reference" to "REVERSAL-${transfer.reference}",
                "idempotency_key" to "reversal-debit-${transfer.transferId}"
            )

            val headers = HttpHeaders()
            headers.contentType = MediaType.APPLICATION_JSON

            restTemplate.postForObject(
                "$bankUrl/api/v1/transfers",
                HttpEntity(request, headers),
                Map::class.java
            )

            logger.info("Source debit compensation successful")
        } catch (e: Exception) {
            logger.error("Failed to compensate source debit", e)
        }
    }
}

@Service
class DestinationCreditStep(
    private val restTemplate: RestTemplate = RestTemplate()
) : SagaStep {
    private val logger = LoggerFactory.getLogger(this::class.java)

    override suspend fun execute(transfer: Transfer): Either<TransferError, Unit> {
        logger.info("Crediting destination account for transfer: ${transfer.transferId}")

        val bankUrl = if (transfer.destinationAccount.routingNumber.startsWith("021")) {
            "http://localhost:8181" // US Bank
        } else {
            "http://localhost:8182" // CA Bank
        }

        try {
            val request = mapOf(
                "transfer_type" to "credit",
                "routing_number" to transfer.destinationAccount.routingNumber,
                "account_number" to transfer.destinationAccount.accountNumber,
                "amount" to (transfer.destinationAmount ?: transfer.sourceAmount).toString(),
                "currency" to transfer.destinationCurrency,
                "reference" to transfer.reference,
                "idempotency_key" to "credit-${transfer.transferId}"
            )

            val headers = HttpHeaders()
            headers.contentType = MediaType.APPLICATION_JSON

            val response = restTemplate.postForObject(
                "$bankUrl/api/v1/transfers",
                HttpEntity(request, headers),
                Map::class.java
            )

            if (response?.get("status") == "failed") {
                return TransferError.BankError(
                    "Destination credit failed: ${response["failure_reason"]}"
                ).left()
            }

            logger.info("Destination credit successful for transfer: ${transfer.transferId}")
            return Unit.right()

        } catch (e: Exception) {
            logger.error("Error crediting destination account", e)
            return TransferError.BankError("Failed to credit destination account: ${e.message}").left()
        }
    }

    override suspend fun compensate(transfer: Transfer) {
        logger.info("Compensating destination credit for transfer: ${transfer.transferId}")

        val bankUrl = if (transfer.destinationAccount.routingNumber.startsWith("021")) {
            "http://localhost:8181"
        } else {
            "http://localhost:8182"
        }

        try {
            val request = mapOf(
                "transfer_type" to "debit",
                "routing_number" to transfer.destinationAccount.routingNumber,
                "account_number" to transfer.destinationAccount.accountNumber,
                "amount" to (transfer.destinationAmount ?: transfer.sourceAmount).toString(),
                "currency" to transfer.destinationCurrency,
                "reference" to "REVERSAL-${transfer.reference}",
                "idempotency_key" to "reversal-credit-${transfer.transferId}"
            )

            val headers = HttpHeaders()
            headers.contentType = MediaType.APPLICATION_JSON

            restTemplate.postForObject(
                "$bankUrl/api/v1/transfers",
                HttpEntity(request, headers),
                Map::class.java
            )

            logger.info("Destination credit compensation successful")
        } catch (e: Exception) {
            logger.error("Failed to compensate destination credit", e)
        }
    }
}

@Service
class LedgerRecordStep : SagaStep {
    private val logger = LoggerFactory.getLogger(this::class.java)

    override suspend fun execute(transfer: Transfer): Either<TransferError, Unit> {
        logger.info("Recording transfer in ledger: ${transfer.transferId}")

        // In production, this would call the Ledger Service
        // For now, simulate ledger recording
        delay(50)

        // Generate ledger transaction ID
        val ledgerTransactionId = UUID.randomUUID()
        logger.info("Ledger transaction created: $ledgerTransactionId")

        return Unit.right()
    }

    override suspend fun compensate(transfer: Transfer) {
        logger.info("Reversing ledger entries for transfer: ${transfer.transferId}")

        // In production, would create reversal entries in ledger
        delay(50)
    }
}