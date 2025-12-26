package apex.treasury

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.cache.annotation.EnableCaching
import org.springframework.data.jpa.repository.config.EnableJpaAuditing
import org.springframework.kafka.annotation.EnableKafka
import org.springframework.scheduling.annotation.EnableScheduling

@SpringBootApplication
@EnableKafka
@EnableCaching
@EnableJpaAuditing
@EnableScheduling
class TreasuryApplication

fun main(args: Array<String>) {
    runApplication<TreasuryApplication>(*args)
}

