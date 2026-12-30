import dev.zacsweers.metro.gradle.OptionalBindingBehavior

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.android.kmpLibrary)
    alias(libs.plugins.metro)
    alias(libs.plugins.roborazzi)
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

    // Compiled only: the compiler refuses the JVM and Android APIs in the common code. No test and
    // no app runs on it.
    wasmJs {
        // `LocalBringIntoViewSpec` is stable in the Android library, still experimental here.
        compilerOptions { optIn.add("androidx.compose.foundation.ExperimentalFoundationApi") }
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        // As for wasmJs.
        it.compilerOptions { optIn.add("androidx.compose.foundation.ExperimentalFoundationApi") }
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
            implementation(libs.coil.network.core)
            implementation(libs.kotlinx.serialization.json)
        }
        androidMain.dependencies {
            implementation(libs.coil.network.okhttp)
            implementation(libs.media3.exoplayer)
            implementation(libs.media3.exoplayer.hls)
            implementation(libs.media3.ui)
            implementation(libs.media3.ffmpeg.decoder)
        }
        iosMain.dependencies {
            implementation(libs.coil.network.ktor3)
            // The engine of Coil's requests.
            implementation(libs.ktor.client.darwin)
        }
        iosTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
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

tasks.check { dependsOn("compileKotlinWasmJs") }
