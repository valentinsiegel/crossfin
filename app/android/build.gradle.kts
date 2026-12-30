import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.aboutlibraries)
}

// versionCode: one more for each pull request merged on main (they are squash-merged).
// A shallow clone counts only its own commits: the release workflow checks out the full history.
val commitCount: Int =
    providers
        .exec { commandLine("git", "rev-list", "--count", "HEAD") }
        .standardOutput
        .asText
        .get()
        .trim()
        .toInt()

android {
    namespace = "dev.naison.crossfin"
    compileSdk {
        version =
            release(libs.versions.androidCompileSdk.get().toInt()) {
                minorApiLevel = libs.versions.androidCompileSdkMinor.get().toInt()
            }
    }

    defaultConfig {
        applicationId = "dev.naison.crossfin"
        minSdk = libs.versions.androidMinSdk.get().toInt()
        targetSdk = libs.versions.androidTargetSdk.get().toInt()
        versionCode = commitCount
        versionName = "${providers.gradleProperty("crossfin.version").get()}.$commitCount"
        // Where updates come from. -Pcrossfin.updateUrl=https://... gives another server to a test
        // build; the updater asks nothing of an address that is not https.
        val updateUrl =
            providers.gradleProperty("crossfin.updateUrl").getOrElse("https://api.github.com")
        buildConfigField("String", "UPDATE_URL", "\"$updateUrl\"")
    }

    buildFeatures { buildConfig = true }

    // The release key stays on the machine that builds: local.properties gives its file and
    // passwords. Without them the release APK is built unsigned.
    val local =
        Properties().apply {
            rootProject.file("local.properties").takeIf { it.exists() }?.reader()?.use(::load)
        }
    val releaseKey =
        local.getProperty("crossfin.release.storeFile")?.let { path ->
            signingConfigs.create("release") {
                storeFile = file(path)
                storePassword = local.getProperty("crossfin.release.storePassword")
                keyAlias = local.getProperty("crossfin.release.keyAlias")
                keyPassword = local.getProperty("crossfin.release.keyPassword")
            }
        }

    buildTypes {
        debug {
            // Debug and release install side by side.
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = releaseKey
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":data:jellyfin"))
    implementation(project(":ui:app"))
    implementation(libs.androidx.activityCompose)
    testImplementation(kotlin("test-junit"))
    testImplementation(libs.robolectric)
}

// Settings › About › Open-source licences: the plugin lists the release build's dependencies with
// their licences.
aboutLibraries {
    // The licence texts are in the repository: the build does not download them.
    offlineMode = true
    collect { filterVariants.add("release") }
}

val licencesJson = licencesJson("exportLibraryDefinitions", "licences.json")

androidComponents {
    onVariants {
        it.sources.assets?.addGeneratedSourceDirectory(licencesJson, LicencesJson::output)
    }
}
