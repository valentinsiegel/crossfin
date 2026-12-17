package dev.naison.crossfin.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import dev.naison.crossfin.ui.TV_1080P
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Home boards: top bar, hero buttons, "Continue watching" and poster rows, tabs, toasts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class HomeScreenshotTest {
    private val libraries = listOf("Films", "Séries", "Animés", "True crime")

    /** Board Main: focus on the first "Continue watching" card. */
    @Test
    fun main() = captureBoard {
        TopBar(TimeFormat.Hours24, tabs = libraries, onSearch = {}, onSettings = {})
        Column(Modifier.offset(x = 96.bp, y = 204.bp), verticalArrangement = Arrangement.spacedBy(16.bp)) {
            BasicText("L'Odyssée", style = Type.HeroTitle)
            Row(Modifier.padding(top = 12.bp), horizontalArrangement = Arrangement.spacedBy(16.bp)) {
                Button("Play", {}, icon = Icons.Play, size = ButtonSize.Hero)
                Button("More", {}, size = ButtonSize.Hero)
            }
        }
        val cards = listOf(
            Triple("Blade Runner 2099", "S1 E2", 0.24f), Triple("Dexter: Resurrection", "S2 E2", null),
            Triple("House", "S5 E22", 0.89f), Triple("Nathan for You", "S1 E3", null), Triple("New Girl", "S4 E10", 0.42f),
        )
        TitledRow("Continue watching", cards, { it.first }, Modifier.offset(y = 700.bp)) { (title, sub, progress) ->
            ContinueCard(
                title, sub, PICTURE, ImageKind.Episode, progress, {},
                if (title == cards.first().first) Modifier.focusedAtStart() else Modifier,
            )
        }
    }

    /** Board HoHero: focus on Play. */
    @Test
    fun heroPlay() = captureBoard {
        TopBar(TimeFormat.Hours24, tabs = libraries, onSearch = {}, onSettings = {})
        Row(Modifier.offset(x = 96.bp, y = 478.bp), horizontalArrangement = Arrangement.spacedBy(16.bp)) {
            Button("Play", {}, Modifier.focusedAtStart(), icon = Icons.Play, size = ButtonSize.Hero)
            Button("More", {}, size = ButtonSize.Hero)
        }
    }

    /** Board HoTab: focus on the first tab. */
    @Test
    fun tabFocused() = captureBoard { TopBar(TimeFormat.Hours24, tabs = libraries, tabFocus = focusAtStart(), onSearch = {}, onSettings = {}) }

    /** Board ShFocusSearch, with the 12-hour clock of HoClock12. */
    @Test
    fun searchFocused() = captureBoard { TopBar(TimeFormat.Hours12, Modifier.focusedAtStart(), tabs = libraries, onSearch = {}, onSettings = {}) }

    /** Board HomeRows: posters with badges, focus on the first one. */
    @Test
    fun posterRows() = captureBoard {
        TopBar(TimeFormat.Hours24, tabs = libraries, onSearch = {}, onSettings = {})
        Column(Modifier.offset(y = 150.bp), verticalArrangement = Arrangement.spacedBy(56.bp)) {
            val films = listOf("Resident Evil", "You Can See Everything", "Primetime", "L'Odyssée", "Hope", "Undertone", "La Fin d'Oak Street", "Borderline")
            TitledRow("Recently added in Films", films, { it }) {
                PosterCard(
                    it, PICTURE, ImageKind.Film, {},
                    if (it == films.first()) Modifier.focusedAtStart() else Modifier,
                    watched = it == "You Can See Everything",
                )
            }
            val shows = listOf("Dexter: Resurrection" to 6, "Yellowjackets" to 4, "Sweetpea" to 2, "Dark" to 26, "Nathan for You" to 29, "Blade Runner 2099" to 7, "House" to 69, "How I Met Your Mother" to 208)
            TitledRow("Recently added in Séries", shows, { it.first }) { (title, left) ->
                PosterCard(
                    title, PICTURE, ImageKind.Show, {}, remaining = left,
                    newBadge = when (title) {
                        "Dexter: Resurrection" -> NewBadge.Season
                        "Blade Runner 2099" -> NewBadge.Series
                        else -> null
                    },
                )
            }
        }
    }

    /** Boards HoTabsMany and HoTabsManyEnd: 12 libraries, focus on the first, then the last. */
    @Test
    fun tabsManyStart() = captureBoard { TopBar(TimeFormat.Hours24, tabs = MANY, tabFocus = focusAtStart(), onSearch = {}, onSettings = {}) }

    @Test
    fun tabsManyEnd() = captureBoard {
        TopBar(TimeFormat.Hours24, tabs = MANY, selectedTab = MANY.lastIndex, tabFocus = focusAtStart(), onSearch = {}, onSettings = {})
    }

    /** Board HoLoad: loading blocks of the top bar, the hero and a row. */
    @Test
    fun loading() = captureBoard {
        TopBar(TimeFormat.Hours24, tabsLoading = true, onSearch = {}, onSettings = {})
        Column(Modifier.offset(x = 96.bp, y = 204.bp)) {
            Placeholder(560.bp, 72.bp, Modifier.padding(top = 12.bp))
            Placeholder(360.bp, 18.bp, Modifier.padding(top = 34.bp))
            Placeholder(740.bp, 18.bp, Modifier.padding(top = 30.bp))
            Placeholder(600.bp, 18.bp, Modifier.padding(top = 22.bp))
            Row(Modifier.padding(top = 38.bp), horizontalArrangement = Arrangement.spacedBy(16.bp)) {
                Placeholder(170.bp, 68.bp)
                Placeholder(150.bp, 68.bp)
            }
        }
        Column(Modifier.offset(x = 92.bp, y = 700.bp), verticalArrangement = Arrangement.spacedBy(16.bp)) {
            Placeholder(280.bp, 26.bp, Modifier.padding(start = 4.bp, top = 8.bp, bottom = 9.bp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) { repeat(5) { ContinueCardPlaceholder() } }
        }
    }
}

private val MANY = listOf(
    "Films", "Séries", "Animés", "True crime", "Documentaires", "Concerts", "Enfants", "Stand-up",
    "Courts métrages", "Classiques", "Sport", "Musique",
)
