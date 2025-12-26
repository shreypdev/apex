package com.apex.orchestrator.repository

import com.apex.orchestrator.domain.models.Transfer
import com.apex.orchestrator.domain.models.TransferStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Repository
interface TransferRepository : JpaRepository<Transfer, UUID> {
    fun findByTransferId(transferId: UUID): Transfer?
    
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
        @Param("participantId") participantId: UUID,
        @Param("statuses") statuses: List<TransferStatus>,
        pageable: Pageable
    ): Page<Transfer>

    @Query("""
        SELECT COUNT(t) FROM Transfer t
        WHERE t.participantId = :participantId
        AND t.status = :status
        AND t.createdAt >= :since
    """)
    fun countRecentTransfersByStatus(
        @Param("participantId") participantId: UUID,
        @Param("status") status: TransferStatus,
        @Param("since") since: Instant
    ): Long

    @Query("""
        SELECT COALESCE(SUM(t.sourceAmount), 0) FROM Transfer t
        WHERE t.participantId = :participantId
        AND t.sourceCurrency = :currency
        AND t.status = :status
        AND t.createdAt >= :since
    """)
    fun sumRecentTransferAmount(
        @Param("participantId") participantId: UUID,
        @Param("currency") currency: String,
        @Param("status") status: TransferStatus,
        @Param("since") since: Instant
    ): BigDecimal
}
