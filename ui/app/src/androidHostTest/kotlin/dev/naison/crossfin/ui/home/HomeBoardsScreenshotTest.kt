package dev.naison.crossfin.ui.home

import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.test.core.app.ActivityScenario
import com.github.takahirom.roborazzi.captureRoboImage
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.PICTURE
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.settings.SettingsActions
import dev.naison.crossfin.ui.settings.SettingsScreen
import dev.naison.crossfin.ui.settings.SettingsUiState
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import kotlin.time.Duration.Companion.minutes

/** One screenshot per Home and Settings › Account board, with the boards' example texts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
open class HomeBoardsScreenshotTest {
    /** The boards' clock reads 21:47; Robolectric's TV is on 12-hour unless told. */
    @Before
    fun clock24() {
        Settings.System.putString(RuntimeEnvironment.getApplication().contentResolver, Settings.System.TIME_12_24, "24")
    }

    @Test
    fun main() = capture { Home(HomeUiState(CONTENT)) }

    @Test
    fun homeRows() = capture { Home(HomeUiState(CONTENT), "row:films:Resident Evil") }

    @Test
    fun hoHero() = capture { Home(HomeUiState(CONTENT), "play") }

    @Test
    fun hoNoCont() = capture { Home(HomeUiState(CONTENT.copy(continueWatching = emptyList()))) }

    @Test
    fun hoTab() = capture { Home(HomeUiState(CONTENT), "tab:films") }

    @Test
    fun shFocusSearch() = capture { Home(HomeUiState(CONTENT), "search") }

    @Test
    fun hoDots1() = capture { Home(HomeUiState(CONTENT, slide = 1), "dots") }

    /** No carousel slide: the rows start under the top bar. */
    @Test
    fun hoNoCar() = capture { Home(HomeUiState(CONTENT.copy(slides = emptyList()))) }

    @Test
    fun hoLoad() = capture { Home(HomeUiState()) }

    @Test
    fun exitAsk() = capture { Home(HomeUiState(CONTENT, askExit = true)) }

    @Test
    fun hoTabsMany() = capture { Home(HomeUiState(CONTENT.copy(libraries = MANY)), "tab:l0") }

    @Test
    fun hoTabsManyEnd() = capture { Home(HomeUiState(CONTENT.copy(libraries = MANY)), "tab:l11") }

    /** "Same as the TV" with the TV on 12-hour. */
    @Test
    fun hoClock12() {
        Settings.System.putString(RuntimeEnvironment.getApplication().contentResolver, Settings.System.TIME_12_24, "12")
        capture { Home(HomeUiState(CONTENT)) }
    }

    /** The board's focused row ("Sign in automatically") is not built: focus on "Switch user". */
    @Test
    fun setAccount() = capture { SettingsScreen(SettingsUiState("Alex", "Home"), object : SettingsActions {}, {}, rememberFocusMemory("switch-user")) }

    @Test
    fun setSignOutAsk() = capture { SettingsScreen(SettingsUiState("Alex", "Home", askSignOut = true), object : SettingsActions {}, {}) }

    @get:Rule
    val test = TestName()

    @Composable
    private fun Home(state: HomeUiState, focus: String = "") = HomeScreen(state, object : HomeActions {}, rememberFocusMemory(focus))

    /** Like captureBoard, with the class in the file name, so that the French subclass has its own files. */
    private fun capture(content: @Composable BoxScope.() -> Unit) {
        registerActivity()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board(content) } }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            scenario.onActivity { it.window.decorView.captureRoboImage("build/outputs/roborazzi/${javaClass.simpleName}.${test.methodName}.png") }
        }
    }

    companion object {
        val LIBRARIES = listOf(
            Library("films", "Films", LibraryKind.Movies),
            Library("series", "Séries", LibraryKind.Shows),
            Library("anime", "Animés", LibraryKind.Shows),
            Library("crime", "True crime", LibraryKind.Mixed),
        )
        val MANY = listOf(
            "Films", "Séries", "Animés", "True crime", "Documentaires", "Concerts", "Films enfants", "Séries enfants",
            "Courts métrages", "Spectacles", "Classiques", "Films 4K",
        ).mapIndexed { i, name -> Library("l$i", name, LibraryKind.Movies) }

        fun slide(title: String, minutes: Int, genre: String, summary: String) =
            Slide(title, title, FilmFacts(2026, minutes.minutes, genre), summary, PICTURE, ItemKind.Movie, kotlin.time.Duration.ZERO)

        val SLIDES = listOf(
            slide("L'Odyssée", 172, "Adventure", "Après la guerre de Troie, Ulysse affronte la mer et des créatures mythiques pour regagner Ithaque."),
            slide("Hope", 157, "Science Fiction", "À Hope Harbor, près de la zone démilitarisée, le chef de la police enquête sur du bétail retrouvé mort."),
            slide("Resident Evil", 93, "Horror", "Un coursier médical en pleine livraison doit lutter pour sa survie quand une épidémie se déclare."),
        )

        fun cont(title: String, season: Int?, episode: Int?, progress: Float?, year: Int? = null) =
            ContinueEntry(title, title, season, episode, year, PICTURE, if (year == null) ImageKind.Episode else ImageKind.Film, progress, kotlin.time.Duration.ZERO)

        val CONTINUE = listOf(
            cont("Blade Runner 2099", 1, 2, 0.24f),
            cont("Dexter: Resurrection", 2, 2, null),
            cont("House", 5, 22, 0.89f),
            cont("Nathan for You", 1, 3, null),
            cont("New Girl", 4, 10, 0.42f),
            cont("Paprika", null, null, 0.07f, year = 2006),
            cont("Station Eleven", 1, 9, null),
        )

        fun posters(kind: ImageKind, vararg items: Pair<String, Int?>) = items.map { (title, left) ->
            // A count: episodes left of a show; 0 on a film: watched.
            PosterEntry(title, title, PICTURE, kind, watched = left == 0, remaining = left?.takeIf { it > 0 }, open = null)
        }

        val ROWS = listOf(
            LatestRow(
                LIBRARIES[0],
                posters(
                    ImageKind.Film, "Resident Evil" to null, "You Can See Everything" to 0, "Primetime" to 0, "L'Odyssée" to null,
                    "Hope" to 0, "Undertone" to null, "La Fin d'Oak Street" to 0, "Borderline" to null, "Frankenstein" to 0,
                ),
            ),
            LatestRow(
                LIBRARIES[1],
                posters(
                    ImageKind.Show, "Dexter: Resurrection" to 6, "Yellowjackets" to 4, "Sweetpea" to 2, "Dark" to 26, "Nathan for You" to 29,
                    "Blade Runner 2099" to 7, "House" to 69, "How I Met Your Mother" to 208, "American Horror Story" to 39,
                ),
            ),
            LatestRow(
                LIBRARIES[2],
                posters(
                    ImageKind.Show, "South Park" to 262, "Cyberpunk: Edgerunners" to 7, "Futurama" to 155, "The Ghost in the Shell" to 7,
                    "X-Men '97" to 16, "Invincible" to 9, "Jujutsu Kaisen" to 36, "Primal" to 18,
                ),
            ),
            LatestRow(
                LIBRARIES[3],
                posters(
                    ImageKind.Show, "The Widower" to 1, "Prime Suspect: Hunting the Predators" to 1, "I Love You, Now Die" to 2,
                    "The Fire That Took Her" to 0, "The Body Next Door" to 3, "A Child of My Own" to 0, "A Toxic Love Story" to 0,
                    "Maternal Instinct" to 0, "Homicide Squad New Orleans" to 11,
                ),
            ),
        )

        val CONTENT = HomeContent(LIBRARIES, SLIDES, CONTINUE, ROWS)
    }
}

/** The same boards in French, to check that no French text is cut. */
@Config(qualifiers = "fr-$TV_1080P")
class HomeBoardsFrenchScreenshotTest : HomeBoardsScreenshotTest()
