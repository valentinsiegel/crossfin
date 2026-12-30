pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "cross-fin"

include(":core")

include(":data:jellyfin")

include(":ui:app")

include(":app:android")

include(":app:ios")

include(":lint-checks")

include(":konsist-tests")
