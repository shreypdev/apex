package com.apex.fakebank

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.cache.annotation.EnableCaching
import org.springframework.scheduling.annotation.EnableAsync

@SpringBootApplication
@EnableCaching
@EnableAsync
class FakeBankApplication

fun main(args: Array<String>) {
    runApplication<FakeBankApplication>(*args)
}