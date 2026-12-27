plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    id("java-library")
}
kotlin { jvmToolchain(17) }
dependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.serialization.json)
    api(libs.okhttp)
    implementation("com.squareup.okhttp3:okhttp-tls:4.12.0")
    api("com.google.zxing:core:3.5.3")
    implementation(libs.jsoup)
    compileOnly("org.json:json:20250107")
    testImplementation("org.json:json:20250107")
    testImplementation(libs.junit)
}
