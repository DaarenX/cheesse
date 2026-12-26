plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.kotlinSpring)
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
    application
}

group = "xyz.daaren.cheesse"
version = "0.0.1"
application {
    mainClass.set("xyz.daaren.cheesse.CheesseApplicationKt")
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

// Spring Boot's BOM pins kotlinx-coroutines to 1.10.2, which would downgrade the transitive
// coroutines-core-jvm/-reactive below the 1.11.0 core/reactor we declare (NoSuchMethodError at runtime).
// Override the managed version so the whole coroutines family resolves to the catalog version.
extra["kotlin-coroutines.version"] =
    libs.versions.kotlinx.coroutines
        .get()

// Spring's dependency management also forces the Kotlin version of this project on ktlint, which only works with the
// compiler it was built against.
configurations.matching { it.name.startsWith("ktlint") }.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin") requested.version?.let { useVersion(it) }
    }
}

dependencies {
    implementation(projects.shared)
    implementation(libs.spring.boot.starter.data.r2dbc)
    implementation(libs.spring.boot.starter.webflux)
    implementation(libs.reactor.kotlin.extensions)
    implementation(libs.jvm.kotlin.reflect)
    implementation(libs.jvm.kotlinx.coroutines.core)
    implementation(libs.jvm.kotlinx.coroutines.reactor)
    implementation(libs.kotlinx.serialization.json)
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.r2dbc.postgresql)
    testImplementation(libs.spring.boot.starter.data.r2dbc.test)
    testImplementation(libs.spring.boot.starter.webflux.test)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.testcontainers.r2dbc)
    testImplementation(libs.testcontainers.junit.jupiter)
    testImplementation(libs.kotlin.test.junit5)
    testImplementation(libs.jvm.kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit.platform.launcher)
    implementation(libs.chess.lib)
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}
