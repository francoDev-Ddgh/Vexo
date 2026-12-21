import org.gradle.api.initialization.resolve.RepositoriesMode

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
        // NewPipe Extractor is distributed through JitPack.
        maven("https://jitpack.io")
    }
}

rootProject.name = "Vexo"

include(":app")
include(":data")
include(":extractor")
include(":player")
include(":updater")
