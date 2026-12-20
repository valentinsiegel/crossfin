import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "dev.naison.crossfin"
    compileSdk {
        version = release(libs.versions.androidCompileSdk.get().toInt()) {
            minorApiLevel = libs.versions.androidCompileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "dev.naison.crossfin"
        minSdk = libs.versions.androidMinSdk.get().toInt()
        targetSdk = libs.versions.androidTargetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"
    }

    // The release key stays on the machine that builds: local.properties gives its file and passwords.
    // Without them the release APK is built unsigned.
    val local = Properties().apply {
        rootProject.file("local.properties").takeIf { it.exists() }?.reader()?.use(::load)
    }
    val releaseKey = local.getProperty("crossfin.release.storeFile")?.let { path ->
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
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":data:jellyfin"))
    implementation(project(":ui:app"))
    implementation(libs.androidx.activityCompose)
}
