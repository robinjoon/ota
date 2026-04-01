package com.ota

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class OtaApplication

fun main(args: Array<String>) {
    runApplication<OtaApplication>(*args)
}
