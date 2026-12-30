plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.kmpLibrary)
}

kotlin {
    android {
        namespace = "dev.naison.crossfin.core"
        compileSdk {
            version =
                release(libs.versions.androidCompileSdk.get().toInt()) {
                    minorApiLevel = libs.versions.androidCompileSdkMinor.get().toInt()
                }
        }
        minSdk = libs.versions.androidMinSdk.get().toInt()
        withHostTest {}
    }

    // Compiled only: the compiler refuses the JVM and Android APIs in the common code. No test and
    // no app runs on it.
    wasmJs()

    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

tasks.check { dependsOn("compileKotlinWasmJs") }
