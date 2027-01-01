import org.jetbrains.compose.desktop.application.dsl.TargetFormat
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    id("org.jetbrains.compose") version "1.8.2"
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":core:audio"))
    implementation(project(":core:library"))
    implementation(project(":core:playback"))
    implementation(project(":core:visualization"))
    implementation(project(":core:network"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.foundation)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.jsoup)
    implementation("org.json:json:20250107")
    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "dev.noloquideus.nothingplayer.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "Nothing Player"
            packageVersion = providers.environmentVariable("DESKTOP_VERSION").orElse("0.10.58").get()
            description = "Nothing Player for Windows"
            vendor = "Noloquideus"
            appResourcesRootDir.set(layout.buildDirectory.dir("runtime"))
            modules("java.desktop", "java.logging", "java.net.http", "java.sql", "jdk.crypto.ec", "jdk.httpserver")
            windows {
                iconFile.set(project.file("src/main/resources/app-icon.ico"))
                perUserInstall = true
                dirChooser = true
                shortcut = true
                menuGroup = "Nothing Player"
                upgradeUuid = "7e46eaf5-7a4b-4b54-afdd-85710ad5a51b"
            }
        }
    }
}

val desktopSmoke by tasks.registering(JavaExec::class) {
    group = "verification"
    dependsOn(tasks.named("classes"))
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("dev.noloquideus.nothingplayer.desktop.MainKt")
    args("--self-test")
    if (providers.gradleProperty("noAudioDevice").isPresent) args("--no-device")
    systemProperty("nothing.desktop.devResources", layout.buildDirectory.dir("runtime/windows-x64").get().asFile.absolutePath)
}

tasks.withType<JavaExec>().configureEach {
    if (name == "run") {
        systemProperty("nothing.desktop.devResources", layout.buildDirectory.dir("runtime/windows-x64").get().asFile.absolutePath)
    }
}
val desktopUiSmoke by tasks.registering(JavaExec::class) {
    group = "verification"
    dependsOn(tasks.named("classes"))
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("dev.noloquideus.nothingplayer.desktop.MainKt")
    args("--ui-smoke")
    systemProperty("nothing.desktop.devResources", layout.buildDirectory.dir("runtime/windows-x64").get().asFile.absolutePath)
}

// Off-screen, deterministic documentation screenshots; never opens or changes the real library.
val desktopReadmeScreenshots by tasks.registering(JavaExec::class) {
    group = "documentation"
    dependsOn(tasks.named("testClasses"))
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("dev.noloquideus.nothingplayer.desktop.DesktopReadmeScreenshots")
    args(rootProject.layout.projectDirectory.dir("docs/screenshots").asFile.absolutePath)
    systemProperty("nothing.desktop.devResources", layout.buildDirectory.dir("runtime/windows-x64").get().asFile.absolutePath)
}

// Isolated state fixtures for visual QA; no real room or library access.
val connectVisualSmoke by tasks.registering(JavaExec::class) {
    group = "verification"
    dependsOn(tasks.named("testClasses"))
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("dev.noloquideus.nothingplayer.desktop.ConnectVisualSmoke")
    args(layout.buildDirectory.dir("connect-previews").get().asFile.absolutePath)
    systemProperty("nothing.desktop.devResources", layout.buildDirectory.dir("runtime/windows-x64").get().asFile.absolutePath)
}