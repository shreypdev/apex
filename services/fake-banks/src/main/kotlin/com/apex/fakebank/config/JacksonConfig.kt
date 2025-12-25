package com.apex.fakebank.config

import com.apex.fakebank.domain.TransferType
import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.databind.DeserializationContext
import com.fasterxml.jackson.databind.JsonDeserializer
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.module.SimpleModule
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary

class TransferTypeDeserializer : JsonDeserializer<TransferType>() {
    override fun deserialize(p: JsonParser, ctxt: DeserializationContext): TransferType {
        val value = p.text.uppercase()
        return TransferType.valueOf(value)
    }
}

@Configuration
class JacksonConfig {

    @Bean
    @Primary
    fun objectMapper(): ObjectMapper {
        val mapper = ObjectMapper()

        // Register JavaTimeModule for Java 8 time support
        mapper.registerModule(JavaTimeModule())

        // Register Kotlin module
        mapper.registerKotlinModule()

        // Register custom deserializers
        val module = SimpleModule()
        module.addDeserializer(TransferType::class.java, TransferTypeDeserializer())
        mapper.registerModule(module)

        return mapper
    }
}