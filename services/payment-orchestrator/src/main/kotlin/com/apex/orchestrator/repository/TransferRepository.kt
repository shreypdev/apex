package com.apex.orchestrator.repository

import com.apex.orchestrator.domain.models.Transfer
import com.apex.orchestrator.domain.models.TransferStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
interface TransferRepository : JpaRepository<Transfer, UUID> {
    fun findByTransferIdAndParticipantId(transferId: UUID, participantId: UUID): Transfer?

    fun findByIdempotencyKey(idempotencyKey: String): Transfer?

    fun findByParticipantId(participantId: UUID, pageable: Pageable): Page<Transfer>

    fun findByParticipantIdAndStatus(
        participantId: UUID,
        status: TransferStatus,
        pageable: Pageable
    ): Page<Transfer>

    fun findByParticipantIdAndSourceCurrency(
        participantId: UUID,
        currency: String,
        pageable: Pageable
    ): Page<Transfer>

    @Query("""
        SELECT t FROM Transfer t
        WHERE t.participantId = :participantId
        AND t.status IN :statuses
        ORDER BY t.createdAt DESC
    """)
    fun findActiveTransfers(
        participantId: UUID,
        statuses: List<TransferStatus>,
        pageable: Pageable
    ): Page<Transfer>

    @Query("""
        SELECT COUNT(t) FROM Transfer t
        WHERE t.participantId = :participantId
        AND t.status = :status
        AND t.createdAt >= CURRENT_TIMESTAMP - INTERVAL '24 hours'
    """)
    fun countRecentTransfersByStatus(participantId: UUID, status: TransferStatus): Long

    @Query("""
        SELECT SUM(t.sourceAmount) FROM Transfer t
        WHERE t.participantId = :participantId
        AND t.sourceCurrency = :currency
        AND t.status = :status
        AND t.createdAt >= CURRENT_TIMESTAMP - INTERVAL '24 hours'
    """)
    fun sumRecentTransferAmount(
        participantId: UUID,
        currency: String,
        status: TransferStatus
    ): java.math.BigDecimal?
}