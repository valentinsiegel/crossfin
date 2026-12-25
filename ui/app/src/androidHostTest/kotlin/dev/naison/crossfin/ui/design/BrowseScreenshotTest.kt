package dev.naison.crossfin.ui.design

import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Library, show detail and cast boards: grid, letter rail, pills, episode and person cards. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class BrowseScreenshotTest {
    /** The boards' clock reads 21:47; Robolectric's TV is on 12-hour unless told. */
    @Before
    fun clock24() {
        Settings.System.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.System.TIME_12_24,
            "24",
        )
    }

    private val libraries = listOf("Films", "Séries", "Animés", "True crime")
    private val letters = listOf("#") + ('A'..'Z').map { it.toString() }
    private val empty = setOf("#", "J", "Q", "U", "V", "Z")

    /** Board Library: Séries selected, letter A current, focus on the first poster. */
    @Test(timeout = TEST_TIMEOUT)
    fun library() = captureBoard {
        TopBar(onBack = {}, tabs = libraries, selectedTab = 1, onSearch = {}, onSettings = {})
        Rail(focusA = false)
        val shows = (1..8).map { "Show $it" }
        Row(
            Modifier.offset(x = 180.bp, y = 134.bp),
            horizontalArrangement = Arrangement.spacedBy(20.bp),
        ) {
            shows.forEach {
                PosterCard(
                    it,
                    PICTURE,
                    ImageKind.Show,
                    {},
                    if (it == shows.first()) Modifier.focusedAtStart() else Modifier,
                    size = PosterSize.Grid,
                    watched = it == "Show 1",
                    remaining = if (it == "Show 2") 12 else null,
                )
            }
        }
    }

    /** Board LiLetter: focus on the letter A. */
    @Test(timeout = TEST_TIMEOUT)
    fun letterFocused() = captureBoard {
        TopBar(onBack = {}, tabs = libraries, selectedTab = 0, onSearch = {}, onSettings = {})
        Rail(focusA = true)
    }

    /** Board ShLoad1: loading grid. */
    @Test(timeout = TEST_TIMEOUT)
    fun libraryLoading() = captureBoard {
        TopBar(onBack = {}, tabs = libraries, selectedTab = 0, onSearch = {}, onSettings = {})
        Column(
            Modifier.offset(x = 180.bp, y = 134.bp),
            verticalArrangement = Arrangement.spacedBy(26.bp),
        ) {
            repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) {
                    repeat(8) { PosterCardPlaceholder(size = PosterSize.Grid) }
                }
            }
        }
    }

    /** Board Detail: Season 4 selected, focus on episode 10 (in progress), cast row below. */
    @Test(timeout = TEST_TIMEOUT) fun showDetail() = captureBoard { Detail(focusEpisode = true) }

    /** Board SdPillFocus: focus on Season 5, Season 4 keeps its outline. */
    @Test(timeout = TEST_TIMEOUT)
    fun seasonPillFocused() = captureBoard { Detail(focusEpisode = false) }

    /** Board SdLoad: placeholders of episodes and cast. */
    @Test(timeout = TEST_TIMEOUT)
    fun showDetailLoading() = captureBoard {
        Column(
            Modifier.offset(x = 96.bp, y = 616.bp),
            verticalArrangement = Arrangement.spacedBy(36.bp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) {
                repeat(5) { EpisodeCardPlaceholder() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) {
                repeat(6) { PersonCardPlaceholder() }
            }
        }
    }

    /** Boards ShImgKinds and SdNoImg: "no picture" placeholders, an episode focused. */
    @Test(timeout = TEST_TIMEOUT)
    fun noPicture() = captureBoard {
        Row(
            Modifier.offset(x = 96.bp, y = 300.bp),
            horizontalArrangement = Arrangement.spacedBy(64.bp),
        ) {
            PosterCard("Film", null, ImageKind.Film, {})
            PosterCard("TV show", null, ImageKind.Show, {})
            EpisodeCard("Episode", "22 min", null, {}, Modifier.focusedAtStart())
            PersonCard("Person", null, null, {})
            Portrait(null)
        }
    }

    /** Board PersonDown: posters with a sub-line and episodes, focus on the first poster. */
    @Test(timeout = TEST_TIMEOUT)
    fun castRows() = captureBoard {
        Column(Modifier.offset(y = 200.bp), verticalArrangement = Arrangement.spacedBy(36.bp)) {
            val shows = listOf("New Girl" to "Jess", "Ben and Kate" to "Kate", "Elf" to "Jovie")
            TitledRow("TV shows", shows, { it.first }, count = 3) { (title, role) ->
                PosterCard(
                    title,
                    PICTURE,
                    ImageKind.Show,
                    {},
                    if (title == "New Girl") Modifier.focusedAtStart() else Modifier,
                    subtitle = role,
                    watched = title == "New Girl",
                )
            }
            val episodes = listOf("S1 E1 · Pilot", "S2 E4 · Neighbors", "S7 E8 · Engram Pattersky")
            TitledRow("Episodes", episodes, { it }, count = 35) {
                EpisodeCard(it, "New Girl", PICTURE, {}, watched = it.startsWith("S1"))
            }
        }
    }

    /** Board SearchKeys: letter grid, focus on K; film detail badges of board Film. */
    @Test(timeout = TEST_TIMEOUT)
    fun searchKeysAndBadges() = captureBoard {
        Column(
            Modifier.offset(x = 96.bp, y = 230.bp),
            verticalArrangement = Arrangement.spacedBy(8.bp),
        ) {
            val keys = ('A'..'Z').map { it.toString() } + (1..9).map { it.toString() } + "0"
            keys.chunked(6).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.bp)) {
                    line.forEach {
                        Key(
                            it,
                            {},
                            Modifier.width(76.bp)
                                .then(if (it == "K") Modifier.focusedAtStart() else Modifier),
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.bp)) {
                Key("Space", {}, Modifier.width(244.bp), wide = true)
                Key("Delete", {}, Modifier.width(244.bp), wide = true)
            }
        }
        Row(
            Modifier.offset(x = 760.bp, y = 230.bp),
            horizontalArrangement = Arrangement.spacedBy(8.bp),
        ) {
            RatingBadge("12")
            QualityBadge("4K")
            QualityBadge("HDR10")
            QualityBadge("DTS-HD MA 5.1")
        }
    }

    @androidx.compose.runtime.Composable
    private fun Rail(focusA: Boolean) {
        Column(Modifier.offset(x = 98.bp, y = 134.bp)) {
            letters.forEach { l ->
                Letter(
                    l,
                    "Jump to $l",
                    selected = l == "A" && !focusA,
                    enabled = l !in empty || (focusA && l == "#"),
                    onClick = {},
                    modifier = if (focusA && l == "A") Modifier.focusedAtStart() else Modifier,
                )
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Detail(focusEpisode: Boolean) {
        Box(Modifier.offset(x = 96.bp, y = 54.bp)) { IconButton(Icons.Back, "Back", {}) }
        Column(Modifier.offset(x = 96.bp, y = 134.bp).width(760.bp)) {
            BasicText("New Girl", style = Type.DetailTitle)
            BasicText(
                "Schmidt quickly regrets trying to understand the politics of a girl fight when one breaks out between Jess and Cece. Meanwhile, Nick goes on a date with Tran's granddaughter, whom Winston believes is hiding a secret.",
                Modifier.padding(top = 200.bp),
                style = Type.DetailSummary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            Modifier.offset(x = 92.bp, y = 540.bp),
            horizontalArrangement = Arrangement.spacedBy(8.bp),
        ) {
            (1..7).forEach { n ->
                Pill(
                    "Season $n",
                    n == 4,
                    {},
                    if (!focusEpisode && n == 5) Modifier.focusedAtStart() else Modifier,
                )
            }
        }
        val episodes =
            listOf(
                "9 · Thanksgiving IV" to "21 min",
                "10 · Girl Fight" to "22 min",
                "11 · LAXmas" to "22 min",
                "12 · Shark" to "22 min",
                "13 · Coming Out" to "22 min",
                "14 · Swuit" to "22 min",
            )
        Row(
            Modifier.offset(x = 96.bp, y = 616.bp),
            horizontalArrangement = Arrangement.spacedBy(20.bp),
        ) {
            episodes.forEach { (title, length) ->
                EpisodeCard(
                    title,
                    length,
                    PICTURE,
                    {},
                    if (focusEpisode && title.startsWith("10")) Modifier.focusedAtStart()
                    else Modifier,
                    progress = if (title.startsWith("10")) 0.42f else null,
                    watched = title.startsWith("9"),
                )
            }
        }
        val cast =
            listOf(
                "Zooey Deschanel" to "Jessica \"Jess\" Day",
                "Jake Johnson" to "Nick Miller",
                "Max Greenfield" to "Schmidt",
                "Lamorne Morris" to "Winston Bishop",
                "Hannah Simone" to "Cecilia \"Cece\" Parikh",
                "Damon Wayans Jr." to "Coach",
            )
        TitledRow(
            "Cast",
            cast,
            { it.first },
            Modifier.offset(y = 878.bp).padding(top = 0.bp),
            small = true,
        ) { (name, role) ->
            PersonCard(name, role, PICTURE, {})
        }
    }
}
