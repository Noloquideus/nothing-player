plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    id("java-library")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation(libs.junit)
    compileOnly("org.json:json:20250107")
    testImplementation("org.json:json:20250107")
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.serialization.json)
}
