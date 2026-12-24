import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

detekt {
    buildUponDefaultConfig = true
    ignoreFailures = true
}

ktlint {
    ignoreFailures.set(true)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
    arg("room.expandProjection", "true")
}

android {
    namespace = "dev.noloquideus.nothingplayer"
    compileSdk = 36
    ndkVersion = "29.0.14206865"

    defaultConfig {
        applicationId = "dev.noloquideus.nothingplayer"
        minSdk = 33
        targetSdk = 36
        versionCode = providers.environmentVariable("APP_VERSION_CODE").orNull?.toIntOrNull() ?: 26
        versionName = providers.environmentVariable("APP_VERSION_NAME").orNull ?: "0.10.49"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        create("release") {
            val signingStoreFile = providers.environmentVariable("ANDROID_SIGNING_STORE_FILE").orNull
            if (!signingStoreFile.isNullOrBlank()) {
                storeFile = file(signingStoreFile)
                storePassword = providers.environmentVariable("ANDROID_SIGNING_STORE_PASSWORD").orNull
                keyAlias = providers.environmentVariable("ANDROID_SIGNING_KEY_ALIAS").orNull
                keyPassword = providers.environmentVariable("ANDROID_SIGNING_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        jniLibs.useLegacyPackaging = true
        jniLibs.pickFirsts += "**/libc++_shared.so"
    }

    sourceSets["androidTest"].assets.srcDir("schemas")
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/third-party-assets").get().asFile)
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/changelog-assets").get().asFile)
    sourceSets["main"].jniLibs.srcDir(layout.buildDirectory.dir("generated/sotf-jni").get().asFile)
}

// Build the pinned upstream SotF Rust crate as part of the APK, for both local
// builds and CI. The Rust target and Android linker must be installed first.
val buildSotfRust by tasks.registering(Exec::class) {
    val manifest = file("src/main/rust/sotfbridge/Cargo.toml")
    val sdkPath = System.getenv("ANDROID_HOME") ?: Properties().apply {
        rootProject.file("local.properties").inputStream().use { load(it) }
    }.getProperty("sdk.dir")
    val ndkBin = file("$sdkPath/ndk/${android.ndkVersion}/toolchains/llvm/prebuilt/" +
        (if (System.getProperty("os.name").startsWith("Windows")) "windows-x86_64/bin" else "linux-x86_64/bin"))
    val windows = System.getProperty("os.name").startsWith("Windows")
    val linker = ndkBin.resolve("aarch64-linux-android33-clang" + if (windows) ".cmd" else "")
    environment("CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER", linker.absolutePath)
    environment("RUSTUP_TOOLCHAIN", "stable")
    environment("CC_aarch64_linux_android", linker.absolutePath)
    environment("AR_aarch64_linux_android", ndkBin.resolve("llvm-ar" + if (windows) ".exe" else "").absolutePath)
    commandLine("cargo", "build", "--manifest-path", manifest.absolutePath, "--target", "aarch64-linux-android", "--release", "--locked")
    inputs.files(fileTree("src/main/rust/sotfbridge") { include("Cargo.toml", "Cargo.lock", "src/**") })
    outputs.file(layout.buildDirectory.file("generated/sotf-jni/arm64-v8a/libnothing_sotf_bridge.so"))
    doLast {
        val source = file("src/main/rust/sotfbridge/target/aarch64-linux-android/release/libnothing_sotf_bridge.so")
        val target = layout.buildDirectory.file("generated/sotf-jni/arm64-v8a/libnothing_sotf_bridge.so").get().asFile
        target.parentFile.mkdirs()
        source.copyTo(target, overwrite = true)
    }
}
tasks.matching { it.name.startsWith("merge") && (it.name.endsWith("NativeLibs") || it.name.endsWith("JniLibFolders")) }.configureEach { dependsOn(buildSotfRust) }

val packageLameLicense by tasks.registering(Copy::class) {
    from("src/main/cpp/vendor/lame/COPYING")
    into(layout.buildDirectory.dir("generated/third-party-assets"))
    rename { "LAME-LGPL.txt" }
}

val packageRecognitionLicenses by tasks.registering(Copy::class) {
    from("src/main/rust/songrecfp/AUDILE-GPL-3.0.txt")
    from("src/main/cpp/vendor/chromaprint/LICENSE.md")
    from("src/main/cpp/vendor/chromaprint/src/3rdparty/kissfft/LICENSES/BSD-3-Clause")
    into(layout.buildDirectory.dir("generated/third-party-assets"))
    rename("AUDILE-GPL-3.0.txt", "SONGREC-GPL-3.0.txt")
    rename("LICENSE.md", "CHROMAPRINT-LGPL-2.1.txt")
    rename("BSD-3-Clause", "KISSFFT-BSD-3-Clause.txt")
}

val packageLoudnessLicenses by tasks.registering(Copy::class) {
    from("src/main/cpp/vendor/libebur128/COPYING")
    from("src/main/cpp/vendor/libebur128/queue.txt")
    into(layout.buildDirectory.dir("generated/third-party-assets"))
    rename("COPYING", "LIBEBUR128-MIT.txt")
    rename("queue.txt", "LIBEBUR128-QUEUE.txt")
}

val packageChangelog by tasks.registering(Copy::class) {
    from(rootProject.file("CHANGELOG.md"))
    into(layout.buildDirectory.dir("generated/changelog-assets"))
}

tasks.named("preBuild").configure { dependsOn(packageLameLicense, packageRecognitionLicenses, packageLoudnessLicenses, packageChangelog) }

dependencies {
    implementation(project(":core:audio"))
    implementation(project(":core:library"))
    implementation(project(":core:playback"))
    implementation(project(":core:visualization"))
    implementation(project(":core:network"))

    implementation(files("libs/glyph-matrix-sdk-2.0.aar"))

    implementation(platform(libs.compose.bom))
    implementation(libs.activity.compose)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.navigation.compose)
    implementation(libs.paging.runtime)
    implementation(libs.paging.compose)
    implementation(libs.profileinstaller)
    implementation(libs.metrics.performance)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    implementation(libs.room.paging)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.documentfile)
    implementation(libs.webkit)
    implementation(libs.work.runtime.ktx)
    implementation(libs.whisper.android)
    // Native FFmpeg libraries are used by the isolated PCM resampler adapter,
    // not through the command-oriented yt-dlp wrapper.
    implementation(libs.ffmpegkit.full.gpl)

    // GPLv3 yt-dlp wrapper with bundled Python runtime; FFmpeg is required for MP3 extraction.
    implementation(libs.ytdlp.library)
    implementation(libs.ytdlp.ffmpeg)

    implementation(libs.okhttp)
    implementation(libs.jsoup)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}
