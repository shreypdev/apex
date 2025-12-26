package com.apex.fakebank.controller

import org.springframework.beans.factory.annotation.Value
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class HealthController(
    @Value("\${bank.name:Test Bank}") private val bankName: String,
    @Value("\${bank.type:US}") private val bankType: String
) {

    @GetMapping("/health")
    fun health(): Map<String, Any> {
        return mapOf(
            "status" to "healthy",
            "bank" to bankName,
            "type" to bankType,
            "timestamp" to java.time.Instant.now()
        )
    }
}