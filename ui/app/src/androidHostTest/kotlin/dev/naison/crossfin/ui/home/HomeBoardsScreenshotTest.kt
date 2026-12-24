package dev.naison.crossfin.ui.home

import android.graphics.drawable.ColorDrawable
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.test.core.app.ActivityScenario
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.github.takahirom.roborazzi.captureRoboImage
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.LocalClockMinute
import dev.naison.crossfin.ui.design.PICTURE
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.settings.SettingsActions
import dev.naison.crossfin.ui.settings.SettingsPage
import dev.naison.crossfin.ui.settings.SettingsScreen
import dev.naison.crossfin.ui.settings.SettingsUiState
import java.time.Duration
import kotlin.time.Duration.Companion.minutes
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

/** One screenshot per Home and Settings › Account board, with the boards' example texts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
open class HomeBoardsScreenshotTest {
    /** The boards' clock reads 21:47; Robolectric's TV is on 12-hour unless told. */
    @Before
    fun clock24() {
        Settings.System.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.System.TIME_12_24,
            "24",
        )
    }

    @Test(timeout = TEST_TIMEOUT) fun main() = capture { Home(HomeUiState(CONTENT)) }

    @Test(timeout = TEST_TIMEOUT)
    fun homeRows() = capture { Home(HomeUiState(CONTENT), "row:films:Resident Evil") }

    @Test(timeout = TEST_TIMEOUT) fun hoHero() = capture { Home(HomeUiState(CONTENT), "play") }

    @Test(timeout = TEST_TIMEOUT)
    fun hoNoCont() = capture { Home(HomeUiState(CONTENT.copy(continueWatching = emptyList()))) }

    @Test(timeout = TEST_TIMEOUT) fun hoTab() = capture { Home(HomeUiState(CONTENT), "tab:films") }

    @Test(timeout = TEST_TIMEOUT)
    fun shFocusSearch() = capture { Home(HomeUiState(CONTENT), "search") }

    @Test(timeout = TEST_TIMEOUT)
    fun hoDots1() = capture { Home(HomeUiState(CONTENT, slide = 1), "dots") }

    /** No carousel slide: the rows start under the top bar. */
    @Test(timeout = TEST_TIMEOUT)
    fun hoNoCar() = capture { Home(HomeUiState(CONTENT.copy(slides = emptyList()))) }

    @Test(timeout = TEST_TIMEOUT) fun hoLoad() = capture { Home(HomeUiState()) }

    /**
     * Board HoNoCarLoad's rows: the libraries are known, the carousel has no slide, "Continue
     * watching" and the rows still load.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun hoNoCarLoad() = capture {
        Home(
            HomeUiState(
                CONTENT.copy(
                    slides = emptyList(),
                    continueWatching = null,
                    rows = CONTENT.rows.map { it.copy(items = null) },
                ),
            ),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun exitAsk() = capture { Home(HomeUiState(CONTENT, askExit = true)) }

    @Test(timeout = TEST_TIMEOUT)
    fun continueHold() = capture {
        Home(
            HomeUiState(
                CONTENT,
                holding =
                    CONTENT.continueWatching!!.first()
                        .copy(episodeName = "Episode name", start = 9.minutes),
            ),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun hoTabsMany() = capture { Home(HomeUiState(CONTENT.copy(libraries = MANY)), "tab:l0") }

    @Test(timeout = TEST_TIMEOUT)
    fun hoTabsManyEnd() = capture { Home(HomeUiState(CONTENT.copy(libraries = MANY)), "tab:l11") }

    /** "Same as the TV" with the TV on 12-hour. */
    @Test(timeout = TEST_TIMEOUT)
    fun hoClock12() {
        Settings.System.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.System.TIME_12_24,
            "12",
        )
        capture { Home(HomeUiState(CONTENT)) }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun hoLogoWide() = capture {
        Home(
            oneSlide(
                slide(
                    HUNGER_GAMES,
                    157,
                    "Science Fiction",
                    HUNGER_GAMES_TEXT,
                    "logo:1440x180",
                    2023,
                ),
            ),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun hoLogoTall() = capture {
        val summary =
            "Un cinéaste queer est embauché pour diriger un nouvel épisode d'une franchise Slasher de longue date."
        Home(
            oneSlide(
                slide(
                    "Teenage Sex and Death at Camp Miasma",
                    112,
                    "Comedy",
                    summary,
                    "logo:500x300",
                ),
            ),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun hoNoLogo() = capture {
        Home(
            oneSlide(
                slide(
                    "Sans soleil",
                    104,
                    "Documentary",
                    "Des lettres d'un caméraman-voyageur, Sandor Krasna, lues par une femme.",
                    null,
                    1983,
                ),
            ),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun hoNoLogoLong() = capture {
        val summary =
            "En mars 1871, le peuple parisien refuse la capitulation et se révolte : la Commune de Paris est née."
        Home(oneSlide(slide("La Commune (Paris, 1871)", 208, "War", summary, null, 2003)))
    }

    @Test(timeout = TEST_TIMEOUT)
    fun hoNoLogoLongest() = capture {
        Home(oneSlide(slide(HUNGER_GAMES, 157, "Science Fiction", HUNGER_GAMES_TEXT, null, 2023)))
    }

    /** A light picture behind the top bar. */
    @Test(timeout = TEST_TIMEOUT)
    fun hoLight() = capture {
        val summary =
            "Jerry Lundegaard, vendeur de voitures d'occasion endetté, fait enlever sa femme pour toucher la rançon."
        Home(oneSlide(slide("Fargo", 98, "Crime", summary, "logo:600x160", 1996, LIGHT)))
    }

    /** 11:11, the narrowest time: the clock's pill keeps its width. */
    @Test(timeout = TEST_TIMEOUT)
    fun hoClock1111() =
        capture(minute = 11 * 60 + 11) {
            val summary =
                "Jerry Lundegaard, vendeur de voitures d'occasion endetté, fait enlever sa femme pour toucher la rançon."
            Home(oneSlide(slide("Fargo", 98, "Crime", summary, "logo:600x160", 1996)))
        }

    @Test(timeout = TEST_TIMEOUT)
    fun hoShowSlide() = capture {
        val facts = ShowSlideFacts(2011, 2018, running = false, seasons = 7, genre = "Comedy")
        val summary =
            "Après une rupture difficile, Jess emménage en colocation avec trois célibataires."
        val newGirl =
            slide("New Girl", 0, "", summary)
                .copy(film = null, show = facts, kind = ItemKind.Series)
        Home(oneSlide(newGirl))
    }

    @Test(timeout = TEST_TIMEOUT)
    fun hoTabsManyClock12() {
        Settings.System.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.System.TIME_12_24,
            "12",
        )
        capture(minute = 12 * 60 + 47) {
            Home(HomeUiState(CONTENT.copy(libraries = MANY)), "tab:l0")
        }
    }

    /** The board's focused row ("Sign in automatically") is not built: focus on "Switch user". */
    @Test(timeout = TEST_TIMEOUT)
    fun setAccount() = capture {
        SettingsScreen(
            ACCOUNT_PAGE,
            object : SettingsActions {},
            rememberFocusMemory("switch-user"),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun setSignOutAsk() = capture {
        SettingsScreen(ACCOUNT_PAGE.copy(askSignOut = true), object : SettingsActions {})
    }

    /** Only "Animations" is built in Display: the other rows of the board are not there. */
    @Test(timeout = TEST_TIMEOUT)
    fun setAnim() = capture {
        SettingsScreen(
            SettingsUiState("Alex", "Home", page = SettingsPage.Display),
            object : SettingsActions {},
            rememberFocusMemory("animations"),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun setAnimPick() = capture {
        SettingsScreen(
            SettingsUiState("Alex", "Home", page = SettingsPage.Display, pickAnimations = true),
            object : SettingsActions {},
            rememberFocusMemory("animations"),
        )
    }

    /** Only "HDR formats" is built in Advanced: the other rows of the board are not there. */
    @Test(timeout = TEST_TIMEOUT)
    fun setAdvHdr() = capture {
        SettingsScreen(
            ADVANCED_PAGE.copy(hdrWindow = true),
            object : SettingsActions {},
            rememberFocusMemory("hdr"),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun setAdvHdrPick() = capture {
        SettingsScreen(
            ADVANCED_PAGE.copy(hdrWindow = true, hdrPick = HdrSetting.Hdr10),
            object : SettingsActions {},
            rememberFocusMemory("hdr"),
        )
    }

    @get:Rule val test = TestName()

    @Composable
    private fun Home(state: HomeUiState, focus: String = "") =
        HomeScreen(state, object : HomeActions {}, rememberFocusMemory(focus))

    /** Home on a board that shows one slide among three. */
    private fun oneSlide(slide: Slide) =
        HomeUiState(CONTENT.copy(slides = listOf(slide) + SLIDES.drop(1)))

    /**
     * Like captureBoard, with the class in the file name, so that the French subclass has its own
     * files. Logos load at their size, [LIGHT] as a light picture; the clock reads [minute].
     */
    @OptIn(ExperimentalCoilApi::class)
    private fun capture(minute: Int = 21 * 60 + 47, content: @Composable BoxScope.() -> Unit) {
        registerActivity()
        val pictures = AsyncImagePreviewHandler { request ->
            val data = request.data.toString()
            when {
                data.startsWith("logo:") -> {
                    val (w, h) = data.removePrefix("logo:").split("x").map { it.toInt() }
                    android.graphics.Bitmap.createBitmap(
                            w,
                            h,
                            android.graphics.Bitmap.Config.ARGB_8888,
                        )
                        .apply { eraseColor(0xFFE8E8E8.toInt()) }
                        .asImage()
                }
                data == LIGHT -> ColorDrawable(0xFFE9E4DA.toInt()).asImage()
                else -> ColorDrawable(0xFF34404C.toInt()).asImage()
            }
        }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        CompositionLocalProvider(
                            LocalAsyncImagePreviewHandler provides pictures,
                            LocalClockMinute provides minute,
                        ) {
                            content()
                        }
                    }
                }
            }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            scenario.onActivity {
                it.window.decorView.captureRoboImage(
                    "build/outputs/roborazzi/${javaClass.simpleName}.${test.methodName}.png",
                )
            }
        }
    }

    companion object {
        val LIBRARIES =
            listOf(
                Library("films", "Films", LibraryKind.Movies),
                Library("series", "Séries", LibraryKind.Shows),
                Library("anime", "Animés", LibraryKind.Shows),
                Library("crime", "True crime", LibraryKind.Mixed),
            )
        val MANY =
            listOf(
                    "Films",
                    "Séries",
                    "Animés",
                    "True crime",
                    "Documentaires",
                    "Concerts",
                    "Films enfants",
                    "Séries enfants",
                    "Courts métrages",
                    "Spectacles",
                    "Classiques",
                    "Films 4K",
                )
                .mapIndexed { i, name -> Library("l$i", name, LibraryKind.Movies) }

        fun slide(
            title: String,
            minutes: Int,
            genre: String,
            summary: String,
            logo: String? = LOGO,
            year: Int = 2026,
            image: String = PICTURE,
        ) =
            Slide(
                title,
                title,
                FilmFacts(year, minutes.minutes, genre),
                null,
                summary,
                image,
                logo,
                ItemKind.Movie,
                kotlin.time.Duration.ZERO,
                Screen.Film(title),
            )

        private const val HUNGER_GAMES =
            "Hunger Games - La ballade du serpent et de l'oiseau chanteur"
        private const val HUNGER_GAMES_TEXT =
            "Le jeune Coriolanus Snow devient le mentor de Lucy Gray Baird, tribut du District 12, aux 10e Hunger Games."

        /**
         * The pictures of the logos are not in the design copy: sizes in picture px, as
         * "logo:<width>x<height>".
         */
        const val LOGO = "logo:640x150"
        private const val LIGHT = "light"

        val SLIDES =
            listOf(
                slide(
                    "L'Odyssée",
                    172,
                    "Adventure",
                    "Après la guerre de Troie, Ulysse affronte la mer et des créatures mythiques pour regagner Ithaque.",
                ),
                slide(
                    "Hope",
                    157,
                    "Science Fiction",
                    "À Hope Harbor, près de la zone démilitarisée, le chef de la police enquête sur du bétail retrouvé mort.",
                ),
                slide(
                    "Resident Evil",
                    93,
                    "Horror",
                    "Un coursier médical en pleine livraison doit lutter pour sa survie quand une épidémie se déclare.",
                ),
            )

        fun cont(title: String, season: Int?, episode: Int?, progress: Float?, year: Int? = null) =
            ContinueEntry(
                title,
                title,
                season,
                episode,
                year,
                PICTURE,
                if (year == null) ImageKind.Episode else ImageKind.Film,
                progress,
                kotlin.time.Duration.ZERO,
            )

        val CONTINUE =
            listOf(
                cont("Blade Runner 2099", 1, 2, 0.24f),
                cont("Dexter: Resurrection", 2, 2, null),
                cont("House", 5, 22, 0.89f),
                cont("Nathan for You", 1, 3, null),
                cont("New Girl", 4, 10, 0.42f),
                cont("Paprika", null, null, 0.07f, year = 2006),
                cont("Station Eleven", 1, 9, null),
            )

        fun posters(kind: ImageKind, vararg items: Pair<String, Int?>) =
            items.map { (title, left) ->
                // A count: episodes left of a show; 0 on a film: watched.
                ItemCard(
                    title,
                    title,
                    PICTURE,
                    kind,
                    watched = left == 0,
                    remaining = left?.takeIf { it > 0 },
                )
            }

        val ROWS =
            listOf(
                LatestRow(
                    LIBRARIES[0],
                    posters(
                        ImageKind.Film,
                        "Resident Evil" to null,
                        "You Can See Everything" to 0,
                        "Primetime" to 0,
                        "L'Odyssée" to null,
                        "Hope" to 0,
                        "Undertone" to null,
                        "La Fin d'Oak Street" to 0,
                        "Borderline" to null,
                        "Frankenstein" to 0,
                    ),
                ),
                LatestRow(
                    LIBRARIES[1],
                    posters(
                        ImageKind.Show,
                        "Dexter: Resurrection" to 6,
                        "Yellowjackets" to 4,
                        "Sweetpea" to 2,
                        "Dark" to 26,
                        "Nathan for You" to 29,
                        "Blade Runner 2099" to 7,
                        "House" to 69,
                        "How I Met Your Mother" to 208,
                        "American Horror Story" to 39,
                    ),
                ),
                LatestRow(
                    LIBRARIES[2],
                    posters(
                        ImageKind.Show,
                        "South Park" to 262,
                        "Cyberpunk: Edgerunners" to 7,
                        "Futurama" to 155,
                        "The Ghost in the Shell" to 7,
                        "X-Men '97" to 16,
                        "Invincible" to 9,
                        "Jujutsu Kaisen" to 36,
                        "Primal" to 18,
                    ),
                ),
                LatestRow(
                    LIBRARIES[3],
                    posters(
                        ImageKind.Show,
                        "The Widower" to 1,
                        "Prime Suspect: Hunting the Predators" to 1,
                        "I Love You, Now Die" to 2,
                        "The Fire That Took Her" to 0,
                        "The Body Next Door" to 3,
                        "A Child of My Own" to 0,
                        "A Toxic Love Story" to 0,
                        "Maternal Instinct" to 0,
                        "Homicide Squad New Orleans" to 11,
                    ),
                ),
            )

        val CONTENT = HomeContent(LIBRARIES, SLIDES, CONTINUE, ROWS)
    }
}

/** The same boards in French, to check that no French text is cut. */
@Config(qualifiers = "fr-$TV_1080P")
class HomeBoardsFrenchScreenshotTest : HomeBoardsScreenshotTest()

private val ACCOUNT_PAGE = SettingsUiState("Alex", "Home", page = SettingsPage.Account)
private val ADVANCED_PAGE = SettingsUiState("Alex", "Home", page = SettingsPage.Advanced)
