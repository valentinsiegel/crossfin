plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmpLibrary) apply false
    alias(libs.plugins.metro) apply false
    alias(libs.plugins.roborazzi) apply false
}

// A test that hangs or eats memory fails its task, with its name in the log, instead of the CI runner dying.
val onCi = providers.environmentVariable("CI").isPresent
subprojects {
    tasks.withType<Test>().configureEach {
        timeout = java.time.Duration.ofMinutes(20)
        maxHeapSize = "1g"
        if (onCi) {
            testLogging {
                events("started", "passed", "skipped", "failed")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }
    }
}
