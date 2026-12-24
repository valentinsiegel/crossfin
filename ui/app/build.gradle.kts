import dev.zacsweers.metro.gradle.OptionalBindingBehavior

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.android.kmpLibrary)
    alias(libs.plugins.metro)
    alias(libs.plugins.roborazzi)
    id("com.android.lint")
}

kotlin {
    android {
        namespace = "dev.naison.crossfin.ui"
        compileSdk {
            version =
                release(libs.versions.androidCompileSdk.get().toInt()) {
                    minorApiLevel = libs.versions.androidCompileSdkMinor.get().toInt()
                }
        }
        minSdk = libs.versions.androidMinSdk.get().toInt()
        androidResources { enable = true }
        withHostTest { isIncludeAndroidResources = true }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.compose.resources)
            implementation(libs.navigation3.ui)
            implementation(libs.navigationevent.compose)
            implementation(libs.lifecycle.viewmodel.compose)
            implementation(libs.lifecycle.viewmodel.navigation3)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.okhttp)
            implementation(libs.datastore.preferences)
            implementation(libs.kotlinx.serialization.json)
        }
        androidMain.dependencies {
            implementation(libs.media3.exoplayer)
            implementation(libs.media3.exoplayer.hls)
            implementation(libs.media3.ui)
            implementation(libs.media3.ffmpeg.decoder)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.robolectric)
            implementation(libs.roborazzi)
            implementation(libs.roborazzi.compose)
        }
    }
}

metro {
    // A constructor default stands in for a missing dependency only where @OptionalBinding says so.
    optionalBindingBehavior = OptionalBindingBehavior.REQUIRE_OPTIONAL_BINDING
}

compose.resources {
    packageOfResClass = "dev.naison.crossfin.ui.resources"
}
