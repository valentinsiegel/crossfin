package dev.naison.crossfin.konsist

import com.lemonappdev.konsist.api.container.KoScope
import com.lemonappdev.konsist.api.declaration.KoImportDeclaration
import com.lemonappdev.konsist.api.provider.KoAnnotationProvider
import com.lemonappdev.konsist.api.provider.KoLocationProvider
import com.lemonappdev.konsist.api.provider.KoNameProvider
import org.junit.Assert.assertEquals
import org.junit.Test

/** One word per concept in the names of the code. The words were chosen by the owner. */
class NamingRulesTest : Rules() {
    /** The word of a concept to each word refused for it. */
    private val glossary =
        mapOf(
            "film" to listOf("movie", "movies"),
            "show" to listOf("series"),
            "watched" to listOf("played", "unplayed"),
            "carousel" to listOf("hero"),
            "image" to listOf("picture", "pictures"),
            "window" to listOf("dialog", "dialogs"),
            "sign in, sign out" to listOf("login", "logout", "log in", "log out"),
        )

    /** Names that hold a refused word for another concept. */
    private val otherConcepts =
        listOf(
            // When something was played, not whether it is watched.
            "last played",
            "recently played",
            // How the video fills the screen.
            "picture fit",
        )

    /** The motion values are named after their boards of the design: AnHeroMin, AnHeroNorm. */
    private val known =
        setOf("ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Motion.kt AnHero")

    private val wordStart = Regex("""(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])|[_.\W]+""")

    private fun words(name: String) = name.split(wordStart).joinToString(" ").lowercase()

    /** The refused words in [name], each with the word to use. */
    private fun refused(name: String): List<Pair<String, String>> {
        val words = otherConcepts.fold(" ${words(name)} ") { text, it -> text.replace(it, "") }
        return glossary.flatMap { (word, refused) ->
            refused.filter { " $it " in words }.map { it to word }
        }
    }

    /** Every name given in these files, with its place. The tests' own names are sentences. */
    private fun KoScope.names(): List<Pair<String, Place>> {
        val declarations =
            declarations(includeNested = true, includeLocal = true).filterNot {
                it is KoImportDeclaration ||
                    it is KoAnnotationProvider && it.hasAnnotationWithName("Test")
            }
        val functions = functions(includeNested = true, includeLocal = true)
        val classes = classes(includeNested = true, includeLocal = true)
        return (declarations +
                functions.flatMap { it.parameters } +
                classes.flatMap { c ->
                    c.constructors.flatMap { it.parameters } + c.enumConstants
                })
            .mapNotNull {
                if (it !is KoNameProvider || it !is KoLocationProvider) return@mapNotNull null
                it.name to it.place(it.name)
            }
            .plus(files.map { it.name to Place("${it.rel} (file)", "${it.rel}:1") })
            .distinct()
    }

    @Test
    fun `a name uses the word chosen for its concept`() =
        check(
            why = "Two words for one concept look like two concepts.",
            instead =
                glossary.entries.joinToString("; ") { (word, refused) ->
                    "`$word`, not ${refused.joinToString()}"
                },
            found =
                all.names()
                    .some("name")
                    .filter { refused(it.first).isNotEmpty() }
                    .map {
                        it.second
                    },
            known = known,
        )

    @Test
    fun `a refused word is found as a whole word of a name`() =
        assertEquals(
            listOf("movieId", "MOVIE_ID", "ItemMovie", "unplayedCount", "logIn", "TVSeries"),
            listOf(
                    "movieId",
                    "MOVIE_ID",
                    "ItemMovie",
                    "unplayedCount",
                    "logIn",
                    "TVSeries",
                    "displayed",
                    "logInput",
                    "lastPlayed",
                    "RECENTLY_PLAYED_WINDOW",
                    "PictureFit",
                )
                .filter { refused(it).isNotEmpty() },
        )
}
