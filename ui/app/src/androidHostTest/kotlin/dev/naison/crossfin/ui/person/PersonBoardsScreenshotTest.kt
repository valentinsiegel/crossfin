package dev.naison.crossfin.ui.person

import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.core.CreditType
import dev.naison.crossfin.core.Date
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.PICTURE
import dev.naison.crossfin.ui.design.capture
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

/** One screenshot per cast detail board, with the boards' example texts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
open class PersonBoardsScreenshotTest {
    @Before
    fun clock24() {
        Settings.System.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.System.TIME_12_24,
            "24",
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun person() = capture { Person(PersonUiState(LEGUIZAMO), "Films:f0") }

    @Test(timeout = TEST_TIMEOUT)
    fun personDown() = capture { Person(PersonUiState(LEGUIZAMO), "Shows:s0") }

    @Test(timeout = TEST_TIMEOUT)
    fun caDirector() = capture { Person(PersonUiState(NOLAN), "Films:f0") }

    @Test(timeout = TEST_TIMEOUT) fun caLoad() = capture { Person(PersonUiState(), "") }

    /** Opened from a card that knows the name and the photo. */
    @Test(timeout = TEST_TIMEOUT)
    fun caLoadKnown() = capture {
        Person(PersonUiState(name = "John Leguizamo", image = PICTURE), "")
    }

    @Test(timeout = TEST_TIMEOUT)
    fun caNoImg() = capture { Person(PersonUiState(BLACK), "Episodes:e0") }

    @get:Rule val test = TestName()

    @Composable
    private fun Person(state: PersonUiState, focus: String) =
        PersonScreen(state, object : PersonActions {}, rememberFocusMemory(focus))

    private fun capture(content: @Composable BoxScope.() -> Unit) {
        registerActivity()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board(content) } }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            scenario.capture("${javaClass.simpleName}.${test.methodName}")
        }
    }

    companion object {
        private fun films(
            vararg films: Triple<String, String?, Boolean>,
            roles: List<CreditType> = emptyList(),
        ) = films.mapIndexed { i, (title, character, watched) ->
            CreditCard(ItemCard("f$i", title, PICTURE, ImageKind.Film, watched), character, roles)
        }

        private fun episodes(vararg episodes: Triple<Int, Int, String>, show: String) =
            episodes.mapIndexed { i, (season, number, title) ->
                CreditCard(
                    ItemCard(
                        "e$i",
                        title,
                        PICTURE,
                        ImageKind.Episode,
                        season = season,
                        episode = number,
                        showName = show,
                    ),
                    null,
                    emptyList(),
                )
            }

        val LEGUIZAMO =
            PersonDetail(
                name = "John Leguizamo",
                born = Date(1960, 7, 22),
                birthPlace = "Bogotá, Colombia",
                overview =
                    "John Leguizamo est un acteur, producteur, scénariste et réalisateur américano-colombien, né le 22 juillet 1964 à " +
                        "Bogota (Colombie). Sa famille émigre aux États-Unis alors qu'il n'a que quatre ans et il est alors élevé à New York. " +
                        "Il a étudié le théâtre chez Lee Strasberg et à l'université de New York avec Wynn Handman.",
                image = PICTURE,
                rows =
                    listOf(
                        CreditRow.Films to
                            films(
                                Triple("L'Odyssée", "Eumaeus", false),
                                Triple("Le Menu", "Movie Star", true),
                                Triple("John Wick : Chapitre 2", "Aurelio", false),
                                Triple("John Wick", "Aurelio", false),
                                Triple("#Chef", "Martin", false),
                            ),
                        CreditRow.Shows to
                            listOf(
                                CreditCard(
                                    ItemCard(
                                        "s0",
                                        "When They See Us",
                                        PICTURE,
                                        ImageKind.Show,
                                        true,
                                    ),
                                    "Raymond Santana Sr.",
                                    emptyList(),
                                ),
                            ),
                        CreditRow.Episodes to
                            episodes(
                                Triple(1, 1, "Part One"),
                                Triple(1, 2, "Part Two"),
                                Triple(1, 3, "Part Three"),
                                Triple(1, 4, "Part Four"),
                                show = "When They See Us",
                            ) +
                                episodes(
                                        Triple(5, 3, "Planned Obsolescence"),
                                        show = "BoJack Horseman",
                                    )
                                    .map { it.copy(card = it.card.copy(id = "e4")) },
                    ),
            )

        val NOLAN =
            PersonDetail(
                name = "Christopher Nolan",
                born = Date(1970, 7, 30),
                birthPlace = "Westminster, London, England, UK",
                overview =
                    "Christopher Edward Nolan (né le 30 juillet 1970) est un réalisateur, scénariste et producteur de films " +
                        "anglo-américains. Il est né à Westminster, Londres, en Angleterre, et possède la double nationalité britannique et " +
                        "américaine grâce à sa mère américaine. Il est connu pour avoir écrit et réalisé des films acclamés par la critique tels " +
                        "que Memento (2000), The Prestige (2006), The Dark Knight Trilogy (2005-12), Inception (2010), Interstellar (2014) et " +
                        "Dunkerque (2017). Nolan est le fondateur de la société de production Syncopy Films. Il collabore souvent avec sa femme, " +
                        "la productrice Emma Thomas, et son frère, le scénariste Jonathan Nolan.",
                image = PICTURE,
                rows =
                    listOf(
                        CreditRow.Films to
                            listOf(
                                    "L'Odyssée" to false,
                                    "Oppenheimer" to false,
                                    "Tenet" to true,
                                    "Dunkerque" to false,
                                    "Interstellar" to false,
                                    "The Dark Knight Rises" to false,
                                    "Inception" to false,
                                    "The Dark Knight : Le Chevalier noir" to false,
                                    "Le Prestige" to false,
                                    "Memento" to false,
                                    "Insomnia" to false,
                                )
                                .mapIndexed { i, (title, watched) ->
                                    val writer =
                                        title in
                                            setOf(
                                                "The Dark Knight Rises",
                                                "The Dark Knight : Le Chevalier noir",
                                                "Le Prestige",
                                            )
                                    CreditCard(
                                        ItemCard("f$i", title, PICTURE, ImageKind.Film, watched),
                                        null,
                                        if (writer) listOf(CreditType.Director, CreditType.Writer)
                                        else listOf(CreditType.Director),
                                    )
                                },
                    ),
            )

        val BLACK =
            PersonDetail(
                name = "Andrew Black",
                born = Date(1974, 1, 1),
                birthPlace = "Scotland, UK",
                overview = null,
                image = null,
                rows =
                    listOf(
                        CreditRow.Episodes to
                            episodes(Triple(1, 10, "Buffet Froid"), show = "Hannibal"),
                    ),
            )
    }
}

/** The same boards in French, to check that no French text is cut. */
@Config(qualifiers = "fr-$TV_1080P")
class PersonBoardsFrenchScreenshotTest : PersonBoardsScreenshotTest()
