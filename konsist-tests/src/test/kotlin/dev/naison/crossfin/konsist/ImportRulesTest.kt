package dev.naison.crossfin.konsist

import com.lemonappdev.konsist.api.container.KoScope
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import org.junit.Assert.assertEquals
import org.junit.Test

/** Rules on imports: what a source set, a module or a package may use. Main sources only. */
class ImportRulesTest : Rules() {
    /** The name of a wildcard import is its package: the dot added here makes it match too. */
    private fun KoScope.importing(vararg prefixes: String, except: List<String> = emptyList()) =
        imports
            .some("import")
            .filter { i ->
                val name = i.name + "."
                prefixes.any(name::startsWith) && except.none(name::startsWith)
            }
            .map { it.place(it.name) }

    /** The `androidx` packages published for every Kotlin target. */
    private val multiplatformAndroidx =
        listOf(
            "androidx.compose.",
            "androidx.lifecycle.",
            "androidx.navigation3.",
            "androidx.navigationevent.",
            "androidx.datastore.",
        )

    /**
     * Classes of `java.lang` need no import. After a dot the name is a member of another class,
     * such as `Clock.System`.
     */
    private val javaLang = Regex("""(?<!\.)\b(System|Thread|Runtime)\.""")

    @Test
    fun `commonMain imports no JVM-only and no Android-only API`() =
        check(
            why = "commonMain is compiled for every target; today only Android checks it.",
            instead =
                "a Kotlin or kotlinx API, or an `expect` declaration with its `actual` in androidMain.",
            found =
                main
                    .slice { it.sourceSetName == "commonMain" }
                    .let {
                        it.importing(
                            "java.",
                            "javax.",
                            "android.",
                            "androidx.",
                            except = multiplatformAndroidx,
                        ) + it.matches(javaLang)
                    },
        )

    @Test
    fun `a class of java-lang is found, a member of that name in another class is not`() =
        assertEquals(
            listOf("System.currentTimeMillis()", "Thread.sleep(1)", "val r = Runtime.getRuntime()"),
            listOf(
                    "System.currentTimeMillis()",
                    "Thread.sleep(1)",
                    "val r = Runtime.getRuntime()",
                    "Clock.System.now()",
                    "TimeZoneContext.System.currentTimeZone()",
                    "FileSystem.SYSTEM.read(path)",
                    "val systemThread = 1",
                )
                .filter { javaLang.containsMatchIn(it) },
        )

    @Test
    fun `core imports no Compose, no Jellyfin SDK, no data and no ui package`() =
        check(
            why = "`:core` is the model and the interfaces that the other modules depend on.",
            instead = "put the code in the module that owns the dependency.",
            found =
                core.importing(
                    "androidx.compose.",
                    "org.jetbrains.compose.",
                    "org.jellyfin.",
                    "$APP.data.",
                    "$APP.ui.",
                ),
        )

    @Test
    fun `data-jellyfin imports no ui package`() =
        check(
            why = "The data module does not know the screens.",
            instead = "a type of `:core`.",
            found = data.importing("$APP.ui."),
        )

    private val features = ui.files.mapNotNull { it.feature }.distinct().some("feature package")

    /** The package right under `ui` that holds this file, when it is a feature. */
    private val KoFileDeclaration.feature: String?
        get() = feature(packagee?.name.orEmpty() + ".")

    private fun feature(name: String) =
        name
            .removePrefix("$APP.ui.")
            .takeIf { it != name }
            ?.substringBefore('.', "")
            ?.takeIf {
                it.isNotEmpty() && it != "design"
            }

    @Test
    fun `ui design imports no feature package`() =
        check(
            why = "The design system is used by every feature and knows none of them.",
            instead = "a parameter, or move the shared part into `ui.design`.",
            found =
                ui.slice { it.packagee?.name.orEmpty().startsWith("$APP.ui.design") }
                    .importing(*features.map { "$APP.ui.$it." }.toTypedArray()),
        )

    /** The feature packages that a feature package may import. */
    private val allowed =
        mapOf(
            "detail" to setOf("player"),
            "film" to setOf("detail", "player"),
            "home" to setOf("detail", "player", "update"),
            "settings" to setOf("player", "update"),
            "show" to setOf("detail", "player"),
        )

    @Test
    fun `feature packages import each other only as the table allows`() =
        check(
            why = "Every import between two features makes both harder to change alone.",
            instead =
                "a parameter or a callback given by `ui/App.kt`, or shared code in `ui.design`.",
            found =
                ui.files.flatMap { file ->
                    val from = file.feature ?: return@flatMap emptyList()
                    file.imports.mapNotNull { import ->
                        val to = feature(import.name + ".")?.takeIf { it in features && it != from }
                        if (to == null || to in allowed[from].orEmpty()) null
                        else import.place(import.name.removePrefix("$APP.ui."))
                    }
                },
        )
}
