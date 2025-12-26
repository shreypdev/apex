package com.apex.orchestrator.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain

/**
 * Security configuration for the orchestrator service.
 * 
 * API key validation is handled at the application level (in controllers),
 * not at the Spring Security level. This allows for more flexible key validation
 * and better error responses.
 */
@Configuration
@EnableWebSecurity
class SecurityConfig {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            // Disable CSRF for API (we use API keys)
            .csrf { it.disable() }
            // Disable form login and HTTP basic (API only)
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            // Stateless session (no cookies)
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            // Authorize all requests (API key validation is in controllers)
            .authorizeHttpRequests { auth ->
                auth
                    // Health and actuator endpoints are public
                    .requestMatchers("/actuator/**").permitAll()
                    .requestMatchers("/health/**").permitAll()
                    // API endpoints require API key (validated in controllers)
                    .requestMatchers("/api/**").permitAll()
                    // Everything else requires authentication
                    .anyRequest().authenticated()
            }
        
        return http.build()
    }
}

