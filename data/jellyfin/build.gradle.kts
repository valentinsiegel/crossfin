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
        // The Context stub (TestJellyfin) and android.util.Log return defaults instead of throwing
        // in host tests.
        withHostTest { isReturnDefaultValues = true }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core"))
            implementation(libs.jellyfin.core)
            implementation(libs.kotlin.logging)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.datastore.preferences)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

// Test server credentials from local.properties, passed to host tests only as environment variables
// (system properties would appear in --info logs). Tests skip when absent.
val testCredentials: Provider<Map<String, String>> =
    providers
        .fileContents(rootProject.layout.projectDirectory.file("local.properties"))
        .asText
        .map { text ->
            val properties = Properties().apply { load(text.reader()) }
            mapOf(
                    "CROSSFIN_TEST_SERVER" to "crossfin.test.server",
                    "CROSSFIN_TEST_USER" to "crossfin.test.user",
                    "CROSSFIN_TEST_PASSWORD" to "crossfin.test.password",
                )
                .mapNotNull { (env, key) -> properties.getProperty(key)?.let { env to it } }
                .toMap()
        }
        .orElse(emptyMap())

tasks.withType<Test>().configureEach {
    val credentials = testCredentials.get()
    inputs.property("crossfinTestKeys", credentials.keys.sorted())
    environment(credentials)
}
