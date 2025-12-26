package apex.compliance.repository

import apex.compliance.domain.*
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
interface ComplianceCheckRepository : JpaRepository<ComplianceCheck, UUID> {
    
    fun findByTransferId(transferId: UUID): List<ComplianceCheck>
    
    fun findByTransferIdAndCheckType(transferId: UUID, checkType: CheckType): ComplianceCheck?
    
    fun findByStatus(status: CheckStatus): List<ComplianceCheck>
    
    fun findByParticipantId(participantId: UUID): List<ComplianceCheck>
    
    @Query("SELECT c FROM ComplianceCheck c WHERE c.status = 'MANUAL_REVIEW' ORDER BY c.createdAt ASC")
    fun findPendingReviews(): List<ComplianceCheck>
}

@Repository
interface SanctionsEntryRepository : JpaRepository<SanctionsEntry, UUID> {
    
    fun findByActive(active: Boolean): List<SanctionsEntry>
    
    fun findByListName(listName: String): List<SanctionsEntry>
    
    @Query("""
        SELECT s FROM SanctionsEntry s 
        WHERE s.active = true 
        AND (
            LOWER(s.nameNormalized) LIKE LOWER(CONCAT('%', :name, '%'))
            OR LOWER(s.aliases) LIKE LOWER(CONCAT('%', :name, '%'))
        )
    """)
    fun searchByName(@Param("name") name: String): List<SanctionsEntry>
    
    @Query("""
        SELECT s FROM SanctionsEntry s 
        WHERE s.active = true 
        AND s.countryCodes LIKE CONCAT('%', :countryCode, '%')
    """)
    fun findByCountry(@Param("countryCode") countryCode: String): List<SanctionsEntry>
}

@Repository
interface VelocityRuleRepository : JpaRepository<VelocityRule, UUID> {
    
    fun findByActive(active: Boolean): List<VelocityRule>
    
    fun findByRuleName(ruleName: String): VelocityRule?
    
    fun findByScope(scope: VelocityScope): List<VelocityRule>
    
    fun findByActiveAndScope(active: Boolean, scope: VelocityScope): List<VelocityRule>
}

