pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
        maven(url = "https://plugins.gradle.org/m2/")
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "NothingPlayer"
val coreOnly = providers.gradleProperty("coreOnly").map(String::toBoolean).getOrElse(false)
val desktopOnly = providers.gradleProperty("desktopOnly").map(String::toBoolean).getOrElse(false)
if (!coreOnly && !desktopOnly) {
    include(":app")
}
include(":core:audio", ":core:library", ":core:playback", ":core:visualization", ":core:network")

if (!coreOnly && (desktopOnly || providers.gradleProperty("desktop").map(String::toBoolean).getOrElse(false))) {
    include(":desktop")
}
