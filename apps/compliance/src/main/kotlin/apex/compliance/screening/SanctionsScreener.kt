package apex.compliance.screening

import apex.compliance.domain.SanctionsEntry
import apex.compliance.repository.SanctionsEntryRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.UUID

@Component
class SanctionsScreener(
    private val sanctionsRepository: SanctionsEntryRepository
) {
    private val logger = LoggerFactory.getLogger(this::class.java)
    
    // Match threshold (0.0 to 1.0)
    private val matchThreshold = 0.7
    
    fun screen(name: String, country: String? = null): ScreeningResult {
        logger.info("Screening: $name")
        
        val entries = sanctionsRepository.findByActive(true)
        val matches = mutableListOf<SanctionsMatch>()
        
        for (entry in entries) {
            val score = calculateMatchScore(name, entry)
            if (score >= matchThreshold) {
                matches.add(SanctionsMatch(
                    id = entry.id,
                    name = entry.name,
                    listName = entry.listName,
                    matchScore = score,
                    country = entry.countryCodes
                ))
            }
        }
        
        // Sort by match score descending
        val sortedMatches = matches.sortedByDescending { it.matchScore }
        val isMatched = sortedMatches.isNotEmpty()
        val highestScore = sortedMatches.firstOrNull()?.matchScore ?: 0.0
        
        logger.info("Screening complete: matched=$isMatched, matches=${sortedMatches.size}")
        
        return ScreeningResult(
            matched = isMatched,
            matchScore = highestScore,
            matches = sortedMatches,
            screenedAt = Instant.now()
        )
    }
    
    private fun calculateMatchScore(queryName: String, entry: SanctionsEntry): Double {
        val query = queryName.lowercase().trim()
        val target = entry.nameNormalized.lowercase().trim()
        
        // Exact match
        if (query == target) return 1.0
        
        // Calculate similarity using multiple methods and take the best
        val scores = listOf(
            jaroWinklerSimilarity(query, target),
            containsScore(query, target),
            tokenMatchScore(query, target)
        )
        
        return scores.maxOrNull() ?: 0.0
    }
    
    // Jaro-Winkler similarity (simplified implementation)
    private fun jaroWinklerSimilarity(s1: String, s2: String): Double {
        if (s1 == s2) return 1.0
        if (s1.isEmpty() || s2.isEmpty()) return 0.0
        
        val matchDistance = (maxOf(s1.length, s2.length) / 2) - 1
        val s1Matches = BooleanArray(s1.length)
        val s2Matches = BooleanArray(s2.length)
        
        var matches = 0
        var transpositions = 0
        
        for (i in s1.indices) {
            val start = maxOf(0, i - matchDistance)
            val end = minOf(i + matchDistance + 1, s2.length)
            
            for (j in start until end) {
                if (s2Matches[j] || s1[i] != s2[j]) continue
                s1Matches[i] = true
                s2Matches[j] = true
                matches++
                break
            }
        }
        
        if (matches == 0) return 0.0
        
        var k = 0
        for (i in s1.indices) {
            if (!s1Matches[i]) continue
            while (!s2Matches[k]) k++
            if (s1[i] != s2[k]) transpositions++
            k++
        }
        
        val jaro = (matches.toDouble() / s1.length + 
                    matches.toDouble() / s2.length + 
                    (matches - transpositions / 2.0) / matches) / 3.0
        
        // Winkler modification - boost for common prefix
        var prefix = 0
        for (i in 0 until minOf(4, minOf(s1.length, s2.length))) {
            if (s1[i] == s2[i]) prefix++ else break
        }
        
        return jaro + prefix * 0.1 * (1 - jaro)
    }
    
    // Check if query is contained in target or vice versa
    private fun containsScore(query: String, target: String): Double {
        return when {
            target.contains(query) -> 0.85
            query.contains(target) -> 0.80
            else -> 0.0
        }
    }
    
    // Token-based matching
    private fun tokenMatchScore(query: String, target: String): Double {
        val queryTokens = query.split(" ").filter { it.length > 1 }.toSet()
        val targetTokens = target.split(" ").filter { it.length > 1 }.toSet()
        
        if (queryTokens.isEmpty() || targetTokens.isEmpty()) return 0.0
        
        val intersection = queryTokens.intersect(targetTokens).size
        val union = queryTokens.union(targetTokens).size
        
        return if (union > 0) intersection.toDouble() / union else 0.0
    }
}

// Local DTOs for sanctions screening
data class SanctionsMatch(
    val id: UUID,
    val name: String,
    val listName: String,
    val matchScore: Double,
    val country: String?
)

data class ScreeningResult(
    val matched: Boolean,
    val matchScore: Double,
    val matches: List<SanctionsMatch>,
    val screenedAt: Instant
)
