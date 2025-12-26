package apex.compliance.controller

import apex.compliance.dto.*
import apex.compliance.service.ComplianceService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Compliance API", description = "AML, KYC, and sanctions screening")
class ComplianceController(
    private val complianceService: ComplianceService
) {

    @GetMapping("/health")
    @Operation(summary = "Health check")
    fun health(): Map<String, Any> {
        return mapOf(
            "status" to "healthy",
            "service" to "compliance-service",
            "timestamp" to java.time.Instant.now()
        )
    }

    @PostMapping("/check")
    @Operation(summary = "Run compliance check", description = "Performs all compliance checks for a transfer")
    fun performComplianceCheck(
        @Valid @RequestBody request: ComplianceCheckRequest
    ): ResponseEntity<ComplianceCheckResponse> {
        val response = complianceService.performComplianceCheck(request)
        return ResponseEntity.status(HttpStatus.CREATED).body(response)
    }

    @PostMapping("/sanctions/screen")
    @Operation(summary = "Screen against sanctions lists")
    fun screenSanctions(
        @Valid @RequestBody request: SanctionsScreenRequest
    ): ResponseEntity<SanctionsScreenResponse> {
        val response = complianceService.screenSanctions(request)
        return ResponseEntity.ok(response)
    }

    @PostMapping("/reviews")
    @Operation(summary = "Submit manual review", description = "Complete a manual review for a flagged check")
    fun submitManualReview(
        @Valid @RequestBody request: ManualReviewRequest
    ): ResponseEntity<ManualReviewResponse> {
        val response = complianceService.submitManualReview(request)
        return ResponseEntity.ok(response)
    }

    @GetMapping("/reviews/pending")
    @Operation(summary = "Get pending reviews", description = "List all checks awaiting manual review")
    fun getPendingReviews(): ResponseEntity<List<ComplianceCheckResponse>> {
        val reviews = complianceService.getPendingReviews()
        return ResponseEntity.ok(reviews)
    }
}

