package dev.naison.crossfin.konsist

import org.junit.Assert.assertEquals
import org.junit.Test

/** The list of everything that switches a check off, in code, build scripts and XML. */
class SuppressionsTest : Rules() {
    /** Each suppression with its reason. `x2`: the file holds it twice. */
    private val suppressions =
        mapOf(
            "core/src/commonMain/kotlin/dev/naison/crossfin/core/Updates.kt @Suppress(\"PropertyName\") @Serializable x2" to
                "The properties have the names of the fields in GitHub's JSON.",
            "app/android/src/main/AndroidManifest.xml tools:ignore=\"DataExtractionRules\"" to
                "Nothing is backed up: `allowBackup` is false and the extraction rules exclude all, so no `fullBackupContent` is needed.",
            "app/android/src/main/kotlin/dev/naison/crossfin/AndroidUpdater.kt @Suppress(\"DEPRECATION\") intent.getParcelableExtra(Intent.EXTRA_INTENT)" to
                "Before Android 13, `getParcelableExtra` exists only without the class argument.",
            "app/android/build.gradle.kts @Suppress(\"UNCHECKED_CAST\") private fun Any?.map() = this as Map<String, Any?>" to
                "`JsonSlurper` gives untyped maps.",
            "ui/app/src/androidHostTest/kotlin/dev/naison/crossfin/ui/ServerChangesTest.kt @Suppress(\"UNCHECKED_CAST\") private fun backStackOf(activity: ComponentActivity): SnapshotStateList<Screen> {" to
                "The test reads the back stack by reflection.",
            "ui/app/src/androidHostTest/kotlin/dev/naison/crossfin/ui/FilmAfterPlayerTest.kt @Suppress(\"UNCHECKED_CAST\") private fun backStackOf(activity: ComponentActivity): SnapshotStateList<Screen> {" to
                "The test reads the back stack by reflection.",
            "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Scrolling.kt @Suppress(\"OVERRIDE_DEPRECATION\") override val scrollAnimationSpec: AnimationSpec<Float> = snap()" to
                "`PageScroll` overrides the deprecated `scrollAnimationSpec` so that the scroll is not animated.",
            "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Fields.kt @Suppress(\"DEPRECATION\") @Composable x3" to
                "The fields use the `BasicTextField` that takes a value and `VisualTransformation`, both deprecated for the one that takes a state.",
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
            "build.gradle.kts disable += \"ModifierNodeInspectableProperties\"" to
                "Only the Layout Inspector reads these properties.",
        )

    /** The lines of the build scripts that set an option of a check, each with what it does. */
    private val options =
        mapOf(
            "build.gradle.kts abortOnError = true" to "A lint error fails the build.",
            "build.gradle.kts error += lintErrors" to "Makes the ids of the list errors.",
            "build.gradle.kts error += lintComposeErrors" to "Makes the ids of the list errors.",
            "build.gradle.kts lintErrors holds 14 ids" to "An id taken out is no longer an error.",
            "build.gradle.kts lintComposeErrors holds 16 ids" to
                "An id taken out is no longer an error.",
            "build.gradle.kts disable += lintDisabled" to
                "Applies the `lintDisabled` list, whose entries are in `suppressions`.",
            "build.gradle.kts module.file(\"lint-baseline.xml\").takeIf { it.exists() }?.let { baseline = it }" to
                "Uses a module's `lint-baseline.xml` while the file exists.",
            "build.gradle.kts compilerOptions.allWarningsAsErrors = true" to
                "A compiler warning fails the build.",
            "konsist-tests/build.gradle.kts exclude(\"**/build\", \"**/.*\")" to
                "The inputs of these tests leave out build results and hidden directories.",
        )

    /**
     * The findings that the lint baselines hold: check, file and number. To delete with the
     * findings: the work on the static checks ends without a baseline.
     */
    private val baselines =
        setOf(
            "core/lint-baseline.xml CrossfinForbiddenCall Updates.kt",
            "data/jellyfin/lint-baseline.xml CrossfinForbiddenCall Calls.kt",
            "data/jellyfin/lint-baseline.xml CrossfinForbiddenCall JellyfinBrowse.kt",
            "data/jellyfin/lint-baseline.xml CrossfinWhenElseOnOwnType JellyfinBrowse.kt",
            "ui/app/lint-baseline.xml CrossfinForbiddenCall Detail.android.kt",
            "ui/app/lint-baseline.xml CrossfinForbiddenCall DeviceCapabilities.kt x3",
            "ui/app/lint-baseline.xml CrossfinForbiddenCall ExoPlayerEngine.kt x12",
            "ui/app/lint-baseline.xml CrossfinForbiddenCall ImageCache.kt x2",
            "ui/app/lint-baseline.xml CrossfinForbiddenCall ImageCacheSize.kt",
            "ui/app/lint-baseline.xml CrossfinForbiddenCall LanguageName.android.kt",
            "ui/app/lint-baseline.xml CrossfinForbiddenCall LibraryViewModel.kt",
            "ui/app/lint-baseline.xml CrossfinForbiddenCall Licences.kt",
            "ui/app/lint-baseline.xml CrossfinForbiddenCall Motion.kt",
            "ui/app/lint-baseline.xml CrossfinForbiddenCall PlayerViewModel.kt x2",
            "ui/app/lint-baseline.xml CrossfinOldContentOuterRead LibraryScreen.kt",
            "ui/app/lint-baseline.xml CrossfinOldContentOuterRead SearchScreen.kt x2",
            "ui/app/lint-baseline.xml CrossfinOldContentOuterRead ShowScreen.kt x2",
            "ui/app/lint-baseline.xml CrossfinWhenElseOnOwnType Advanced.kt",
            "ui/app/lint-baseline.xml CrossfinWhenElseOnOwnType Display.kt",
            "ui/app/lint-baseline.xml CrossfinWhenElseOnOwnType HomeScreen.kt",
            "ui/app/lint-baseline.xml CrossfinWhenElseOnOwnType PasswordViewModel.kt",
            "ui/app/lint-baseline.xml CrossfinWhenElseOnOwnType PersonScreen.kt",
            "ui/app/lint-baseline.xml CrossfinWhenElseOnOwnType Playback.kt",
            "ui/app/lint-baseline.xml CrossfinWhenElseOnOwnType PlayerParts.kt",
            "ui/app/lint-baseline.xml CrossfinWhenElseOnOwnType PlayerScreen.kt x2",
            "ui/app/lint-baseline.xml CrossfinWhenElseOnOwnType Subtitles.kt",
            "ui/app/lint-baseline.xml CrossfinWhenElseOnOwnType Updates.kt",
            "ui/app/lint-baseline.xml FrequentlyChangingValue Scrolling.kt",
            "ui/app/lint-baseline.xml ModifierParameter FilmScreen.kt",
            "ui/app/lint-baseline.xml ModifierParameter PersonScreen.kt",
            "ui/app/lint-baseline.xml ModifierParameter PlayerScreen.kt",
            "app/android/lint-baseline.xml CrossfinCatchWithoutCancellation AndroidUpdater.kt",
            "app/android/lint-baseline.xml CrossfinForbiddenCall AndroidUpdater.kt x3",
        )

    /** The annotation by its name: with a package, a use-site target, in brackets or imported. */
    private val annotation = Regex("""\b(Suppress\w*|TargetApi)\b""")
    private val arguments = Regex("""\s*\([^)]*\)""")
    private val noinspection = Regex("""noinspection \w+""")
    private val xml =
        Regex("""tools:(ignore|targetApi)\s*=\s*(["'])[^"']*\2|<!--\s*suppress[^>]*-->""")
    private val baselined =
        Regex("""<issue\s+id="(\w+)".*?<location\s+file="([^"]+)"""", RegexOption.DOT_MATCHES_ALL)

    /** What a build script or `gradle.properties` can use to switch a check off or make it mild. */
    private val option =
        Regex(
            """\b(disable|baseline|lintConfig|abortOnError|\w*[wW]arningsAsErrors|suppressWarnings|freeCompilerArgs|ignore\w*|checkOnly|error|fatal|warning|informational|quiet|checkReleaseBuilds|checkDependencies|onlyIf|\w*[eE]xclu\w*)\b|[eE]nabled\s*[=(]\s*false""",
        )
    private val idList = Regex("""val (lint\w+) =\s*listOf\(([^)]*)\)""")

    /**
     * What switches a check off in the file [name] with this [text], each with its line. In Kotlin
     * and Java: the annotation with the line that follows it, so that it cannot move to a wider
     * declaration. In a build script: the whole line of each option.
     */
    private fun found(name: String, text: String): List<Pair<String, Int>> {
        val extension = name.substringAfterLast('.')
        fun lines(code: String) =
            option.findAll(code).map {
                val first = code.lastIndexOf('\n', it.range.first) + 1
                code.substring(first).substringBefore('\n').trim() to first
            }
        return when {
                name == "lint-baseline.xml" ->
                    baselined.findAll(text).map {
                        val (id, source) = it.destructured
                        "$id ${source.substringAfterLast('/')}" to it.range.first
                    }
                extension == "xml" ->
                    if (name.startsWith("lint")) sequenceOf("" to 0)
                    else xml.findAll(text).map { it.value to it.range.first }
                extension == "properties" ->
                    lines(text.lines().joinToString("\n") { if (it.startsWith("#")) "" else it })
                else -> {
                    val code = text.codeOnly(keepStrings = true)
                    annotation.findAll(text.codeOnly()).map {
                        val end = it.range.last + 1
                        val given = arguments.matchAt(code, end)?.value.orEmpty()
                        val next = code.substring(end + given.length).trim().substringBefore('\n')
                        "@${it.value}$given $next" to it.range.first
                    } +
                        noinspection.findAll(text).map { it.value to it.range.first } +
                        (if (extension == "kts") lines(code).distinct() else emptySequence()) +
                        idList.findAll(code).flatMap { list ->
                            val (name, ids) = list.destructured
                            val each =
                                ids.split(',')
                                    .map { it.trim().trim('"') }
                                    .filter(String::isNotEmpty)
                            if (name == "lintDisabled")
                                each.map { "lint disable $it" to list.range.first }
                            else listOf("$name holds ${each.size} ids" to list.range.first)
                        }
                }
            }
            .toList()
            .map { (what, offset) -> what to text.take(offset).count { it == '\n' } + 1 }
    }

    @Test
    fun `every suppression is on the list of this test, with its reason`() {
        // The sources of the modules, and every build script and lint file of the repository.
        val files =
            modules.flatMap { module ->
                root.resolve("$module/src").walk().filter {
                    it.extension in setOf("kt", "kts", "java", "xml")
                }
            } +
                root
                    .walk()
                    .onEnter { it == root || it.name != "build" && !it.name.startsWith(".") }
                    .filter { it.isFile && it.name.matches(SCANNED) }
        check(
            why = "A suppression hides a finding from everyone after it.",
            instead = "code that passes the check.",
            found =
                files.some("file").flatMap { file ->
                    val path = file.relativeTo(root).path
                    found(file.name, file.readText()).map { (what, line) ->
                        Place("$path $what".trim(), "$path:$line")
                    }
                },
            known = suppressions.keys + options.keys + baselines,
        )
    }

    @Test
    fun `every way to write a suppression is found`() {
        fun texts(name: String, vararg lines: String) =
            found(name, lines.joinToString("\n")).map { it.first }
        assertEquals(
            listOf(
                "@Suppress as Quiet",
                "@Suppress(\"A\") fun a() {}",
                "@Suppress(\"B\") ] fun b() {}",
                "@Suppress(\"C\") val c = 1",
                "@TargetApi(34) fun d() {}",
                "@SuppressLint class E",
                "noinspection F",
            ),
            texts(
                "A.kt",
                "import kotlin.Suppress as Quiet",
                "@kotlin.Suppress(\"A\") fun a() {}",
                "@[Suppress(\"B\")] fun b() {}",
                "@get:Suppress(\"C\") val c = 1",
                "@android.annotation.TargetApi(34) fun d() {}",
                "@SuppressLint",
                "class E",
                "//noinspection F",
                "val text = \"@Suppress in a string\" // @Suppress in a comment",
            ),
        )
        assertEquals(
            listOf("@SuppressWarnings(\"deprecation\") void a() {}"),
            texts("A.java", "@SuppressWarnings(\"deprecation\") void a() {}"),
        )
        assertEquals(
            listOf("tools:ignore='A'", "tools:targetApi=\"34\"", "<!--suppress B -->"),
            texts("a.xml", "<a tools:ignore='A' tools:targetApi=\"34\"/>", "<!--suppress B -->"),
        )
        assertEquals(listOf(""), texts("lint.xml", "<lint/>"))
        assertEquals(
            listOf("Id A.kt", "Id A.kt", "Other B.kt"),
            texts(
                "lint-baseline.xml",
                "<issue id=\"Id\" message=\"m\">\n<location file=\"src/A.kt\" line=\"1\"/></issue>",
                "<issue id=\"Id\" message=\"m\">\n<location file=\"src/A.kt\" line=\"2\"/></issue>",
                "<issue id=\"Other\">\n<location file=\"src/B.kt\"/></issue>",
            ),
        )
        val options =
            arrayOf(
                "lint { abortOnError = false; warningsAsErrors = false }",
                "lint.lintConfig = file(\"quiet.xml\")",
                "lint.error -= \"UseKtx\"",
                "disable += lintDisabled + \"Recycle\"",
                "compilerOptions.allWarningsAsErrors.set(false)",
                "compilerOptions { suppressWarnings = true }",
                "freeCompilerArgs.add(\"-Xsuppress-warning=DEPRECATION\")",
                "tasks.withType<Test>().configureEach { exclude(\"**/Zz*\") }",
                "tasks.named(\"lint\") { enabled = false }",
                "tasks.named(\"ktfmtCheck\") { onlyIf { false } }",
            )
        assertEquals(options.toList(), texts("build.gradle.kts", "plugins { base }", *options))
        assertEquals(
            listOf("kotlin.suppressWarnings=true"),
            texts("gradle.properties", "# no warning", "kotlin.suppressWarnings=true"),
        )
        assertEquals(
            listOf("lint disable A", "lint disable B", "lintErrors holds 2 ids"),
            texts(
                "build.gradle.kts",
                "val lintDisabled = listOf(\"A\", // why\n \"B\")",
                "val lintErrors =\n listOf(\"C\", \"D\")",
            ),
        )
    }

    private companion object {
        val SCANNED = Regex(""".*\.gradle\.kts|gradle\.properties|lint.*\.xml""")
    }
}
