import java.util.Properties

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.kmpLibrary)
    alias(libs.plugins.metro)
}

kotlin {
    android {
        namespace = "dev.naison.crossfin.data.jellyfin"
        compileSdk {
            version =
                release(libs.versions.androidCompileSdk.get().toInt()) {
                    minorApiLevel = libs.versions.androidCompileSdkMinor.get().toInt()
                }
        }
        minSdk = libs.versions.androidMinSdk.get().toInt()
        // android.util.Log returns defaults instead of throwing in host tests.
        withHostTest { isReturnDefaultValues = true }
    }

    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core"))
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.datastore.preferences)
            // The WebSocket client is in the core artifact.
            implementation(libs.ktor.client.core)
        }
        androidMain.dependencies { implementation(libs.ktor.client.okhttp) }
        iosMain.dependencies { implementation(libs.ktor.client.darwin) }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        getByName("androidHostTest").kotlin.srcDir("src/serverTest/kotlin")
    }
}

// The program of src/serverTest signs in to a real Jellyfin server. It is compiled with the host
// tests and run by this task only: `check` does not run it and reads no credential.
tasks.register<JavaExec>("serverTest") {
    group = "verification"
    description = "Checks the data layer against the server of local.properties."
    classpath = tasks.named<Test>("testAndroidHostTest").get().classpath
    mainClass = "dev.naison.crossfin.data.jellyfin.server.ServerTestKt"
    // Read when the task runs, and given as environment variables: system properties would appear
    // in --info logs.
    val localProperties = rootProject.layout.projectDirectory.file("local.properties").asFile
    doFirst {
        val properties = Properties().apply { localProperties.reader().use(::load) }
        listOf("server", "user", "password").forEach { key ->
            properties.getProperty("crossfin.test.$key")?.let {
                environment("CROSSFIN_TEST_${key.uppercase()}", it)
            }
        }
    }
}
