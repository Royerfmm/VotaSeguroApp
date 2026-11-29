pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "votaseguro-mobile"

// core: plain Kotlin (JVM) module with networking, session, validation and screen state.
// It has no Android dependency, so its tests run anywhere, including CI without an Android SDK.
include(":core")
// app: the Android application (Jetpack Compose UI).
include(":app")
