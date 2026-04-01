package com.ota

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.data.jpa.repository.config.EnableJpaAuditing

@EnableJpaAuditing
@SpringBootApplication
class OtaApplication

fun main(args: Array<String>) {
    runApplication<OtaApplication>(*args)
}
