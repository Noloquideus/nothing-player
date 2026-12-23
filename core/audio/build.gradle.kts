plugins {
    alias(libs.plugins.kotlin.jvm)
    id("java-library")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation(libs.junit)
    api(libs.kotlinx.coroutines.core)
}
