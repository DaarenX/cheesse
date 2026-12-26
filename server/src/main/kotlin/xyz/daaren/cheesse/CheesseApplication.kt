package xyz.daaren.cheesse

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class CheesseApplication

fun main(args: Array<String>) {
    runApplication<CheesseApplication>(*args)
}
