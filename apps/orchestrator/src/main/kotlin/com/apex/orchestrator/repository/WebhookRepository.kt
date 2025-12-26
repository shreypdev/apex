package com.apex.orchestrator.repository

import com.apex.orchestrator.domain.models.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

@Repository
interface WebhookSubscriptionRepository : JpaRepository<WebhookSubscription, UUID> {
    
    fun findByParticipantId(participantId: UUID): List<WebhookSubscription>
    
    fun findByParticipantIdAndStatus(
        participantId: UUID, 
        status: WebhookStatus
    ): List<WebhookSubscription>
    
    @Query("""
        SELECT w FROM WebhookSubscription w 
        WHERE w.participantId = :participantId 
        AND w.status = 'ACTIVE' 
        AND :eventType MEMBER OF w.events
    """)
    fun findActiveByParticipantAndEvent(
        participantId: UUID, 
        eventType: String
    ): List<WebhookSubscription>
    
    @Query("""
        SELECT w FROM WebhookSubscription w 
        WHERE w.status = 'ACTIVE' 
        AND :eventType MEMBER OF w.events
    """)
    fun findActiveByEvent(eventType: String): List<WebhookSubscription>
}

@Repository
interface WebhookDeliveryRepository : JpaRepository<WebhookDelivery, UUID> {
    
    fun findByWebhookId(webhookId: UUID): List<WebhookDelivery>
    
    fun findByWebhookIdAndStatus(
        webhookId: UUID, 
        status: DeliveryStatus
    ): List<WebhookDelivery>
    
    fun findByTransferId(transferId: UUID): List<WebhookDelivery>
    
    @Query("""
        SELECT d FROM WebhookDelivery d 
        WHERE d.status = 'RETRYING' 
        AND d.nextRetryAt <= :now
        ORDER BY d.nextRetryAt ASC
    """)
    fun findPendingRetries(now: Instant): List<WebhookDelivery>
    
    @Query("""
        SELECT d FROM WebhookDelivery d 
        WHERE d.status = 'PENDING'
        ORDER BY d.createdAt ASC
    """)
    fun findPendingDeliveries(): List<WebhookDelivery>
    
    @Query("""
        SELECT COUNT(d) FROM WebhookDelivery d 
        WHERE d.webhookId = :webhookId 
        AND d.status = 'FAILED' 
        AND d.createdAt >= :since
    """)
    fun countRecentFailures(webhookId: UUID, since: Instant): Long
}

