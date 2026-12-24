package dev.naison.crossfin.ui.search

import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.test.core.app.ActivityScenario
import com.github.takahirom.roborazzi.captureRoboImage
import dev.naison.crossfin.core.SearchKind
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.PICTURE
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.rememberFocusMemory
import java.time.Duration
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

/** One screenshot per Search board, with the boards' example texts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
open class SearchBoardsScreenshotTest {
    @Before
    fun clock24() {
        Settings.System.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.System.TIME_12_24,
            "24",
        )
    }

    @Test(timeout = TEST_TIMEOUT) fun searchEmptyHint() = capture { Search(SearchUiState()) }

    @Test(timeout = TEST_TIMEOUT)
    fun searchKeys() = capture { Search(SearchUiState("black", ROWS), "key:K") }

    @Test(timeout = TEST_TIMEOUT)
    fun searchDown() = capture { Search(SearchUiState("black", ROWS), "Episodes:e1") }

    @Test(timeout = TEST_TIMEOUT)
    fun searchNoneMsg() = capture { Search(SearchUiState("blackx", emptyList()), "key:X") }

    @Test(timeout = TEST_TIMEOUT)
    fun shImg1() = capture {
        Search(SearchUiState("black", ROWS.dropLast(1) + PEOPLE_NO_PHOTO), "Episodes:e1")
    }

    @Test(timeout = TEST_TIMEOUT)
    fun seResult() = capture { Search(SearchUiState("black", ROWS), "Movies:Black Bear") }

    @Test(timeout = TEST_TIMEOUT)
    fun seLong() = capture {
        Search(SearchUiState("black mirror bandersnatch director", ROWS), "key:K")
    }

    @Test(timeout = TEST_TIMEOUT)
    fun seLoad() = capture { Search(SearchUiState("black", null), "key:K") }

    @Test
    fun seErr() = capture { Search(SearchUiState("blackx", emptyList(), failed = true), "key:X") }

    @get:Rule val test = TestName()

    @Composable
    private fun Search(state: SearchUiState, focus: String = KEY_A) =
        SearchScreen(state, object : SearchActions {}, rememberFocusMemory(focus))

    private fun capture(content: @Composable BoxScope.() -> Unit) {
        registerActivity()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board(content) } }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            scenario.onActivity {
                it.window.decorView.captureRoboImage(
                    "build/outputs/roborazzi/${javaClass.simpleName}.${test.methodName}.png",
                )
            }
        }
    }

    companion object {
        private fun posters(kind: ImageKind, vararg titles: Pair<String, Int?>) =
            titles.map { (title, left) ->
                // A count: episodes left of a show; 0: watched.
                ItemCard(
                    title,
                    title,
                    PICTURE,
                    kind,
                    watched = left == 0,
                    remaining = left?.takeIf { it > 0 },
                )
            }

        private fun people(vararg names: Pair<String, Boolean>) = names.map { (name, photo) ->
            ItemCard(name, name, PICTURE.takeIf { photo }, ImageKind.Person)
        }

        val ROWS =
            listOf(
                ResultRow(
                    SearchKind.Movies,
                    8,
                    posters(
                        ImageKind.Film,
                        "Black Bear" to null,
                        "Black Box Diaries" to null,
                        "Black Dog" to null,
                        "Black Swan" to 0,
                        "BlacKkKlansman : J'ai infiltré le Ku Klux Klan" to null,
                        "Judas and the Black Messiah" to null,
                        "The Insider" to null,
                        "La Chute du faucon noir" to null,
                    ),
                ),
                ResultRow(
                    SearchKind.Shows,
                    3,
                    posters(
                        ImageKind.Show,
                        "Black Mirror" to 1,
                        "Black Sails" to 0,
                        "Orange Is the New Black" to 13,
                    ),
                ),
                ResultRow(
                    SearchKind.Episodes,
                    35,
                    listOf(
                            Triple(1, 3, "Black Spots in the Garage") to "Sweetpea",
                            Triple(1, 19, "Black Flash") to "JUJUTSU KAISEN",
                            Triple(2, 6, "Black Gold and Red Blood") to "The Mentalist",
                            Triple(2, 14, "Black Market") to "Battlestar Galactica (2003)",
                            Triple(4, 3, "Blackbird") to "Peaky Blinders",
                        )
                        .mapIndexed { i, (episode, show) ->
                            ItemCard(
                                "e${i + 1}",
                                episode.third,
                                PICTURE,
                                ImageKind.Episode,
                                season = episode.first,
                                episode = episode.second,
                                showName = show,
                            )
                        },
                ),
                ResultRow(
                    SearchKind.People,
                    38,
                    people(
                        "Alistair Moulton Black" to true,
                        "Asante Blackk" to true,
                        "Becca Blackwell" to true,
                        "Brandon Black" to true,
                        "Catherine Black" to true,
                        "Chris Black" to true,
                    ),
                ),
            )

        /** Board ShImg1: some people have no photo. */
        val PEOPLE_NO_PHOTO =
            ResultRow(
                SearchKind.People,
                38,
                people(
                    "Alistair Moulton Black" to true,
                    "Andrew Black" to false,
                    "Andy Blackburn" to false,
                    "Asante Blackk" to true,
                    "Becca Blackwell" to true,
                    "Bonnie Black" to false,
                    "Brandon Black" to true,
                ),
            )
    }
}

/** The same boards in French, to check that no French text is cut. */
@Config(qualifiers = "fr-$TV_1080P")
class SearchBoardsFrenchScreenshotTest : SearchBoardsScreenshotTest()
