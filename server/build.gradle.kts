plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(ktorLibs.plugins.ktor)
    alias(libs.plugins.kotlin.serialization)
}

group = "com.example"
version = "1.0.0-SNAPSHOT"

application {
    mainClass = "io.ktor.server.netty.EngineMain"
    // Prefer IPv4: on some networks Java's IPv6 attempts to Google stall, which hangs sign-in checks.
    applicationDefaultJvmArgs = listOf("-Djava.net.preferIPv4Stack=true")
}

kotlin {
    jvmToolchain(21)
}
dependencies {
    implementation(ktorLibs.serialization.kotlinx.json)
    implementation(ktorLibs.server.callLogging)
    implementation(ktorLibs.server.config.yaml)
    implementation(ktorLibs.server.contentNegotiation)
    implementation(ktorLibs.server.core)
    implementation(ktorLibs.server.cors)
    implementation(ktorLibs.server.defaultHeaders)
    implementation(ktorLibs.server.hsts)
    implementation(ktorLibs.server.netty)
    implementation(ktorLibs.server.statusPages)
    implementation(libs.exposed.core)
    implementation(libs.exposed.r2dbc)
    implementation(libs.h2database.h2)
    implementation(libs.h2database.r2dbc)
    implementation(libs.logback.classic)
    // Verifies Firebase ID tokens for the image routes (Phase 4)
    implementation(libs.auth0.java.jwt)
    implementation(libs.auth0.jwks.rsa)

    testImplementation(kotlin("test"))
    testImplementation(ktorLibs.server.testHost)
}
