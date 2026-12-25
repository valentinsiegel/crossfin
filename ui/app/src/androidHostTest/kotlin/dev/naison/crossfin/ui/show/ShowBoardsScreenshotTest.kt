package dev.naison.crossfin.ui.show

import android.graphics.Color
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.PICTURE
import dev.naison.crossfin.ui.design.capture
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.detail.PersonEntry
import dev.naison.crossfin.ui.played
import dev.naison.crossfin.ui.rememberFocusMemory
import java.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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

/** One screenshot per show detail board, with the boards' example texts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
open class ShowBoardsScreenshotTest {
    @Before
    fun clock24() {
        Settings.System.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.System.TIME_12_24,
            "24",
        )
    }

    @Test(timeout = TEST_TIMEOUT) fun detail() = capture { Show(NEW_GIRL, "episode:s4e10") }

    @Test(timeout = TEST_TIMEOUT)
    fun sdEpisode() = capture { Show(NEW_GIRL.copy(current = episode(12)), "episode:s4e12") }

    @Test(timeout = TEST_TIMEOUT) fun sdSeason() = capture { Show(NEW_GIRL, "season:s4") }

    @Test(timeout = TEST_TIMEOUT) fun sdPillFocus() = capture { Show(NEW_GIRL, "season:s5") }

    @Test(timeout = TEST_TIMEOUT)
    fun sdPillOpen() = capture {
        Show(
            NEW_GIRL.copy(season = 4, episodes = SEASON_5, rowFocus = "s5e1", rowStart = 0),
            "season:s5",
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun sdSeasonsMany() = capture {
        Show(NEW_GIRL.copy(seasons = (1..24).map { SeasonPill("s$it", "Season $it") }), "season:s4")
    }

    @Test(timeout = TEST_TIMEOUT)
    fun sdHoldProg() = capture { Show(NEW_GIRL.copy(holding = episode(10)), "episode:s4e10") }

    @Test(timeout = TEST_TIMEOUT)
    fun sdHoldNew() = capture {
        Show(NEW_GIRL.copy(current = episode(12), holding = episode(12)), "episode:s4e12")
    }

    @Test(timeout = TEST_TIMEOUT)
    fun sdHoldSeen() = capture {
        Show(NEW_GIRL.copy(current = episode(9), holding = episode(9)), "episode:s4e9")
    }

    @Test(timeout = TEST_TIMEOUT) fun detailCast() = capture { Show(NEW_GIRL, "cast:0:p0") }

    @Test(timeout = TEST_TIMEOUT) fun detailGuests() = capture { Show(NEW_GIRL, "guest:0:g0") }

    @Test(timeout = TEST_TIMEOUT)
    fun sdOneSeason() = capture { Show(WHEN_THEY_SEE_US, "episode:w1") }

    @Test(timeout = TEST_TIMEOUT) fun sdNoImg() = capture { Show(PRIME_SUSPECT, "episode:p1") }

    @Test(timeout = TEST_TIMEOUT) fun sdLoad() = capture { Show(ShowUiState(), "") }

    /** Opened from a card that knows the title, the backdrop and the metadata. */
    @Test(timeout = TEST_TIMEOUT)
    fun sdLoadKnown() = capture { Show(ShowUiState(known = NEW_GIRL.show), "") }

    /** The episodes of Season 4 did not load. */
    @Test(timeout = TEST_TIMEOUT)
    fun sdEpisodesErr() = capture {
        val show =
            NEW_GIRL.show!!.copy(
                overview =
                    "Jessica Day is an offbeat and adorable girl in her late 20s who, after a bad breakup, moves in with three single guys. " +
                        "Goofy, positive, vulnerable and honest to a fault, Jess has faith in people, even when she shouldn't.",
            )
        Show(NEW_GIRL.copy(show = show, episodes = emptyList(), seasonFailed = true), "retrySeason")
    }

    /**
     * Board Detail with its logo: cropped, bottom left of its 100 px box from 155 px (HandNew7).
     */
    @Test(timeout = TEST_TIMEOUT)
    fun detailWithLogo() =
        captureWithPictures({
            Show(NEW_GIRL.copy(show = NEW_GIRL.show!!.copy(logo = LOGO)), "episode:s4e10")
        }) { scenario ->
            assertEquals(Color.WHITE, pixel(scenario, 97, 156))
            assertEquals(Color.WHITE, pixel(scenario, 96 + LOGO_WIDTH - 2, 155 + LOGO_HEIGHT - 2))
            assertNotEquals(Color.WHITE, pixel(scenario, 96 + LOGO_WIDTH + 2, 200))
            assertNotEquals(Color.WHITE, pixel(scenario, 97, 152))
        }

    @get:Rule val test = TestName()

    @Composable
    private fun Show(state: ShowUiState, focus: String) =
        ShowScreen(state, object : ShowActions {}, rememberFocusMemory(focus))

    private fun capture(content: @Composable BoxScope.() -> Unit) {
        registerActivity()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board(content) } }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            scenario.capture("${javaClass.simpleName}.${test.methodName}")
        }
    }

    /**
     * [capture] with Coil's real pipeline, so that the logo is cropped; [check] reads the screen.
     */
    private fun captureWithPictures(
        content: @Composable BoxScope.() -> Unit,
        check: (ActivityScenario<ComponentActivity>) -> Unit,
    ) {
        registerActivity()
        useTestPictures()
        try {
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                scenario.onActivity { it.setContent { Board { WithRealPictures { content() } } } }
                waitForPictures(scenario)
                scenario.capture("${javaClass.simpleName}.${test.methodName}")
                check(scenario)
            }
        } finally {
            resetPictures()
        }
    }

    companion object {
        private val NAMES =
            mapOf(
                9 to "Thanksgiving IV",
                10 to "Girl Fight",
                11 to "LAXmas",
                12 to "Shark",
                13 to "Coming Out",
                14 to "Swuit",
            )
        private val SUMMARIES =
            mapOf(
                9 to
                    "With winter coming and everyone still single, Schmidt initiates a \"Bangs-giving\"-themed Thanksgiving dinner party, to which everyone must bring someone compatible for someone else.",
                10 to
                    "Schmidt quickly regrets trying to understand the politics of a girl fight when one breaks out between Jess and Cece. Meanwhile, Nick goes on a date with Tran's granddaughter, whom Winston believes is hiding a secret.",
                12 to
                    "After Winston graduates from the Police Academy, Nick and Coach worry when they see his new training officer. Meanwhile, Jess uses Schmidt to try and influence a councilwoman to stop the night construction taking place outside the loft.",
            )

        private fun people(vararg names: Pair<String, String>, prefix: String) =
            names.mapIndexed { i, (name, role) ->
                PersonEntry("$prefix$i", name, role, PICTURE)
            }

        private val GUESTS =
            people(
                "Greta Lee" to "Kai",
                "Rebecca Reid" to "Nadia",
                "Jasmyn Rae" to "Sister #1",
                "LeAire George" to "Sister #2",
                prefix = "g",
            )

        fun episode(n: Int) =
            EpisodeEntry(
                id = "s4e$n",
                name = NAMES[n] ?: "Episode $n",
                season = 4,
                number = n,
                runtime = if (n == 9) 21.minutes else 22.minutes,
                overview = SUMMARIES[n],
                image = PICTURE,
                played = n < 10,
                position = if (n == 10) 9.minutes + 14.seconds else kotlin.time.Duration.ZERO,
                guests = GUESTS,
            )

        private val SEASON_5 =
            listOf(
                    "Big Mama P",
                    "What About Fred",
                    "Jury Duty",
                    "No Girl",
                    "Bob & Carol & Nick & Schmidt",
                    "Reagan",
                )
                .mapIndexed { i, name ->
                    EpisodeEntry(
                        "s5e${i + 1}",
                        name,
                        5,
                        i + 1,
                        22.minutes,
                        null,
                        PICTURE,
                        false,
                        kotlin.time.Duration.ZERO,
                        emptyList(),
                    )
                }

        val NEW_GIRL =
            ShowUiState(
                show = ShowFacts("New Girl", PICTURE, PICTURE, 2011, 2018, 7, "Comedy", "TV-14"),
                seasons = (1..7).map { SeasonPill("s$it", "Season $it") },
                season = 3,
                episodes = (1..16).map { episode(it) },
                current = episode(10),
                rowFocus = "s4e10",
                rowStart = 8,
                cast =
                    people(
                        "Zooey Deschanel" to "Jessica \"Jess\" Day",
                        "Jake Johnson" to "Nick Miller",
                        "Max Greenfield" to "Schmidt",
                        "Lamorne Morris" to "Winston Bishop",
                        "Hannah Simone" to "Cecilia \"Cece\" Parikh",
                        "Damon Wayans Jr." to "Coach",
                        prefix = "p",
                    ),
            )

        private val WHEN_THEY_SEE_US_EPISODES =
            listOf("Part One" to 64, "Part Two" to 71, "Part Three" to 73, "Part Four" to 88)
                .mapIndexed { i, (name, minutes) ->
                    EpisodeEntry(
                        "w${i + 1}",
                        name,
                        1,
                        i + 1,
                        minutes.minutes,
                        if (i == 0)
                            "In the spring of 1989, five boys of color are arrested, interrogated and coerced into confessing to the vicious attack of a woman in Central Park."
                        else null,
                        PICTURE,
                        true,
                        kotlin.time.Duration.ZERO,
                        emptyList(),
                    )
                }

        val WHEN_THEY_SEE_US =
            ShowUiState(
                show =
                    ShowFacts(
                        "When They See Us",
                        PICTURE,
                        PICTURE,
                        2019,
                        null,
                        1,
                        "Crime",
                        "TV-MA",
                    ),
                seasons = listOf(SeasonPill("w", "Season 1")),
                episodes = WHEN_THEY_SEE_US_EPISODES,
                current = WHEN_THEY_SEE_US_EPISODES.first(),
                rowFocus = "w1",
                cast =
                    people(
                        "Asante Blackk" to "Kevin Richardson",
                        "Caleel Harris" to "Anton McCray",
                        "Ethan Herisse" to "Yusef Salaam",
                        "Marquis Rodriguez" to "Raymond Santana Jr",
                        "Jharrel Jerome" to "Korey Wise",
                        "Marsha Stephanie Blake" to "Linda McCray",
                        "Niecy Nash" to "Delores Wise",
                        "Kylie Bunbury" to "Angie Richardson",
                        "John Leguizamo" to "Raymond Santana Sr.",
                        prefix = "w",
                    ),
            )

        private val PREDATORS =
            EpisodeEntry(
                "p1",
                "Predators",
                null,
                null,
                97.minutes,
                null,
                null,
                false,
                kotlin.time.Duration.ZERO,
                emptyList(),
            )

        val PRIME_SUSPECT =
            ShowUiState(
                show =
                    ShowFacts(
                        "Prime Suspect: Hunting the Predators",
                        null,
                        null,
                        2025,
                        null,
                        1,
                        "Documentaire",
                        null,
                    ),
                seasons = listOf(SeasonPill("p", "Season 1")),
                episodes = listOf(PREDATORS),
                current = PREDATORS,
                rowFocus = "p1",
            )
    }
}

/** The same boards in French, to check that no French text is cut. */
@Config(qualifiers = "fr-$TV_1080P")
class ShowBoardsFrenchScreenshotTest : ShowBoardsScreenshotTest()
