import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins { alias(libs.plugins.kotlin.jvm) }

dependencies {
    testImplementation(libs.konsist)
    testImplementation(libs.junit)
}

// The rules read the other modules as files, not as Gradle dependencies. These files are declared
// as inputs: the tests run again when one of them changes and are up to date otherwise.
val modules =
    rootProject.subprojects
        .filter { it != project && it.file("src").isDirectory }
        .map { it.projectDir.relativeTo(rootDir).path }

tasks.test {
    inputs
        .files(modules.map { fileTree(rootDir.resolve("$it/src")) })
        .withPropertyName("scannedSources")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    inputs
        .files(
            (modules + ".").flatMap { module ->
                listOf("build.gradle.kts", "settings.gradle.kts", "lint.xml", "lint-baseline.xml")
                    .map { rootDir.resolve("$module/$it") }
            },
        )
        .withPropertyName("scannedScripts")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("modules", modules.joinToString(","))
    // A failure prints the whole message of the rule, on every machine.
    testLogging { exceptionFormat = TestExceptionFormat.FULL }
}
