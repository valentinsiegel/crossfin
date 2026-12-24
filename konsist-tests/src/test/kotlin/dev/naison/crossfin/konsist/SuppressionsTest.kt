package dev.naison.crossfin.konsist

import java.io.File
import org.junit.Test

/** The list of everything that switches a check off, in code, build scripts and XML. */
class SuppressionsTest : Rules() {
    /** Each suppression with its reason. `x2`: the file holds it twice. */
    private val suppressions =
        mapOf(
            "core/src/commonMain/kotlin/dev/naison/crossfin/core/Updates.kt @Suppress(\"PropertyName\") x2" to
                "The properties have the names of the fields in GitHub's JSON.",
            "app/android/src/main/AndroidManifest.xml tools:ignore=\"DataExtractionRules\"" to
                "Nothing is backed up: `allowBackup` is false and the extraction rules exclude all, so no `fullBackupContent` is needed.",
            "app/android/src/main/kotlin/dev/naison/crossfin/AndroidUpdater.kt @Suppress(\"DEPRECATION\")" to
                "Before Android 13, `getParcelableExtra` exists only without the class argument.",
            "app/android/build.gradle.kts @Suppress(\"UNCHECKED_CAST\")" to
                "`JsonSlurper` gives untyped maps.",
            "ui/app/src/androidHostTest/kotlin/dev/naison/crossfin/ui/ServerChangesTest.kt @Suppress(\"UNCHECKED_CAST\")" to
                "The test reads the back stack by reflection.",
            "ui/app/src/androidHostTest/kotlin/dev/naison/crossfin/ui/FilmAfterPlayerTest.kt @Suppress(\"UNCHECKED_CAST\")" to
                "The test reads the back stack by reflection.",
            "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Scrolling.kt @Suppress(\"OVERRIDE_DEPRECATION\")" to
                "`PageScroll` overrides the deprecated `scrollAnimationSpec` so that the scroll is not animated.",
            "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Fields.kt @Suppress(\"DEPRECATION\") x3" to
                "The fields use the `BasicTextField` that takes a value and `VisualTransformation`, both deprecated for the one that takes a state.",
            "build.gradle.kts disable" to "Applies the `lintDisabled` list, whose entries follow.",
            "build.gradle.kts baseline" to
                "Uses a module's `lint-baseline.xml` while the file exists.",
            "build.gradle.kts lint disable GradleDependency" to
                "The result depends on what was published that day.",
            "build.gradle.kts lint disable NewerVersionAvailable" to
                "The result depends on what was published that day.",
            "build.gradle.kts lint disable AndroidGradlePluginVersion" to
                "The result depends on what was published that day.",
            "build.gradle.kts lint disable InsecureBaseConfiguration" to
                "A Jellyfin server on a home network is reached over http.",
            "build.gradle.kts lint disable VectorPath" to
                "The banner is the app's logo, drawn once by the TV launcher.",
            "build.gradle.kts lint disable ModifierNodeInspectableProperties" to
                "Only the Layout Inspector reads these properties.",
            "build.gradle.kts lint disable UnknownIssueId" to
                "The Compose ids are unknown in a module without Compose.",
        )

    /** To delete with the findings they hold: the work on the static checks ends without them. */
    private val temporary =
        setOf(
            "core/lint-baseline.xml",
            "data/jellyfin/lint-baseline.xml",
            "ui/app/lint-baseline.xml",
            "app/android/lint-baseline.xml",
        )

    private val annotation = Regex("""@(file:)?Suppress\w*(\([^)]*\))?""")
    private val noinspection = Regex("""noinspection \w+""")
    private val lintOption =
        Regex(
            """\b(disable|baseline|ignoreFailures|ignoreWarnings|checkOnly|warning|informational|ignore)\b""",
        )
    private val lintDisabled = Regex("""val lintDisabled =\s*listOf\(([^)]*)\)""")
    private val xmlIgnore = Regex("""tools:ignore="[^"]*"""")

    private fun found(file: File): List<String> {
        val text = file.readText()
        if (file.extension == "xml") {
            return if (file.name.startsWith("lint")) listOf("")
            else xmlIgnore.findAll(text).map { it.value }.toList()
        }
        val code = text.codeOnly(keepStrings = true)
        val options =
            if (file.extension == "kts") lintOption.findAll(text.codeOnly()) else emptySequence()
        return (annotation.findAll(code) + noinspection.findAll(text) + options)
            .map { it.value }
            .toList() +
            lintDisabled.find(code)?.groupValues?.get(1).orEmpty().split(',').mapNotNull {
                it.trim().trim('"').takeIf(String::isNotEmpty)?.let { id -> "lint disable $id" }
            }
    }

    @Test
    fun `every suppression is on the list of this test, with its reason`() {
        val files =
            (modules + ".").flatMap { module ->
                root.resolve("$module/src").walk().filter {
                    it.extension in setOf("kt", "kts", "xml")
                } + root.resolve(module).listFiles { file -> file.name.matches(SCANNED) }.orEmpty()
            }
        check(
            why = "A suppression hides a finding from everyone after it.",
            instead = "code that passes the check.",
            found =
                files.some("file").flatMap { file ->
                    val path = file.relativeTo(root).path
                    found(file)
                        .groupingBy { it }
                        .eachCount()
                        .map { (what, count) ->
                            Place("$path $what${if (count > 1) " x$count" else ""}".trim(), path)
                        }
                },
            known = suppressions.keys + temporary,
        )
    }

    private companion object {
        val SCANNED = Regex("""(build|settings)\.gradle\.kts|lint(-baseline)?\.xml""")
    }
}
