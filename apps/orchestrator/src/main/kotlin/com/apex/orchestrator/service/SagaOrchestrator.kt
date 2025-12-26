package com.apex.orchestrator.service

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import com.apex.orchestrator.domain.models.*
import com.apex.orchestrator.repository.TransferRepository
import com.apex.orchestrator.service.steps.*
import kotlinx.coroutines.*
import org.slf4j.LoggerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

@Service
class SagaOrchestrator(
    private val transferRepository: TransferRepository,
    private val complianceService: ComplianceCheckStep,
    private val liquidityCheckStep: LiquidityCheckStep,
    private val sourceDebitStep: SourceDebitStep,
    private val destinationCreditStep: DestinationCreditStep,
    private val ledgerRecordStep: LedgerRecordStep,
    private val kafkaTemplate: KafkaTemplate<String, Any>
) {
    private val logger = LoggerFactory.getLogger(this::class.java)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Transactional
    suspend fun executeTransferSaga(transfer: Transfer): Either<TransferError, Transfer> {
        logger.info("Starting saga for transfer: ${transfer.transferId}")

        return try {
            // Update status to processing
            transfer.status = TransferStatus.PROCESSING
            transferRepository.save(transfer)

            // Execute saga steps in sequence
            val steps = listOf(
                SagaStepDef("COMPLIANCE_CHECK") { complianceService.execute(it) },
                SagaStepDef("LIQUIDITY_CHECK") { liquidityCheckStep.execute(it) },
                SagaStepDef("SOURCE_DEBIT") { sourceDebitStep.execute(it) },
                SagaStepDef("DESTINATION_CREDIT") { destinationCreditStep.execute(it) },
                SagaStepDef("LEDGER_RECORD") { ledgerRecordStep.execute(it) }
            )

            val completedSteps = mutableListOf<String>()

            for (step in steps) {
                logger.info("Executing saga step: ${step.name}")
                
                when (val result = executeStep(step, transfer)) {
                    is Either.Left -> {
                        logger.error("Saga step ${step.name} failed: ${result.value.message}")

                        // Trigger compensation for completed steps
                        compensateSaga(transfer, completedSteps.reversed())

                        transfer.status = TransferStatus.FAILED
                        transfer.failureReason = result.value.message
                        transferRepository.save(transfer)

                        publishEvent(TransferEvent(
                            transferId = transfer.transferId,
                            status = TransferStatus.FAILED,
                            failureReason = result.value.message
                        ))

                        return result
                    }
                    is Either.Right -> {
                        logger.info("Saga step ${step.name} completed successfully")
                        completedSteps.add(step.name)
                    }
                }
            }

            // All steps completed successfully
            transfer.status = TransferStatus.COMPLETED
            transfer.completedAt = Instant.now()
            val completedTransfer = transferRepository.save(transfer)

            publishEvent(TransferEvent(
                transferId = transfer.transferId,
                status = TransferStatus.COMPLETED
            ))

            logger.info("Saga completed successfully for transfer: ${transfer.transferId}")
            completedTransfer.right()

        } catch (e: Exception) {
            logger.error("Unexpected error in saga execution", e)
            transfer.status = TransferStatus.FAILED
            transfer.failureReason = e.message
            transferRepository.save(transfer)

            TransferError.SystemError(e.message ?: "Unknown error").left()
        }
    }

    private suspend fun executeStep(
        step: SagaStepDef,
        transfer: Transfer
    ): Either<TransferError, Unit> {
        return withContext(Dispatchers.IO) {
            withTimeout(30000) { // 30 second timeout per step
                step.action(transfer)
            }
        }
    }

    private suspend fun compensateSaga(
        transfer: Transfer,
        stepsToCompensate: List<String>
    ) {
        logger.info("Starting compensation for transfer: ${transfer.transferId}")

        for (stepName in stepsToCompensate) {
            try {
                when (stepName) {
                    "SOURCE_DEBIT" -> sourceDebitStep.compensate(transfer)
                    "DESTINATION_CREDIT" -> destinationCreditStep.compensate(transfer)
                    "LEDGER_RECORD" -> ledgerRecordStep.compensate(transfer)
                    // Compliance and liquidity checks don't need compensation
                }
                logger.info("Compensated step: $stepName")
            } catch (e: Exception) {
                logger.error("Failed to compensate step $stepName", e)
                // Continue with other compensations even if one fails
            }
        }
    }

    private fun publishEvent(event: TransferEvent) {
        try {
            kafkaTemplate.send("transfers", event.transferId.toString(), event)
        } catch (e: Exception) {
            logger.error("Failed to publish event", e)
        }
    }
}

// Simple step definition without external dependencies
data class SagaStepDef(
    val name: String,
    val action: suspend (Transfer) -> Either<TransferError, Unit>
)

data class TransferEvent(
    val transferId: UUID,
    val status: TransferStatus,
    val timestamp: Instant = Instant.now(),
    val failureReason: String? = null
)

sealed class TransferError(open val message: String) {
    data class ValidationError(override val message: String) : TransferError(message)
    data class ComplianceError(override val message: String) : TransferError(message)
    data class InsufficientFundsError(override val message: String) : TransferError(message)
    data class BankError(override val message: String) : TransferError(message)
    data class SystemError(override val message: String) : TransferError(message)
    data class TimeoutError(override val message: String) : TransferError(message)
}
