package dev.naison.crossfin.konsist

import com.lemonappdev.konsist.api.container.KoScope
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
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

    // Guard: no place breaks this rule today.
    // `:data:jellyfin` is not checked: the Jellyfin SDK it wraps is for the JVM only (owner's
    // decision).
    @Test
    fun `commonMain imports no JVM-only and no Android-only API`() =
        check(
            why = "commonMain is compiled for every target; today only Android checks it.",
            instead =
                "a Kotlin or kotlinx API, or an `expect` declaration with its `actual` in androidMain.",
            found =
                main
                    .slice {
                        it.sourceSetName == "commonMain" && !it.rel.startsWith("data/jellyfin/")
                    }
                    .let {
                        it.importing(
                            "java.",
                            "javax.",
                            "android.",
                            "androidx.",
                            except = multiplatformAndroidx,
                        ) +
                            // Classes of `java.lang` need no import.
                            it.matches(Regex("""\b(System|Thread|Runtime)\."""))
                    },
        )

    // Guard: no place breaks this rule today.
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

    // Guard: no place breaks this rule today.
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

    // Guard: no place breaks this rule today.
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
            "home" to setOf("detail", "player", "settings", "update"),
            "screensaver" to setOf("start"),
            "settings" to setOf("update"),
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
            // `player` and `settings` import each other. When one direction is gone, the other one
            // moves to the table.
            known =
                setOf(
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerViewModel.kt settings.bibliographic",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/About.kt player.BAR_TRACK",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Playback.kt player.QUALITIES",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Playback.kt player.units",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Subtitles.kt player.SUBTITLE_LINE_HEIGHT",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Subtitles.kt player.SubtitleText",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Subtitles.kt player.languageName",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Subtitles.kt player.subtitleBottom",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Subtitles.kt player.subtitleColour",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Subtitles.kt player.subtitleTextSize",
                ),
        )
}
