package dev.naison.crossfin.ui.film

import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.test.core.app.ActivityScenario
import com.github.takahirom.roborazzi.captureRoboImage
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.PICTURE
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.show.PersonEntry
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
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** One screenshot per film detail board, with the boards' example texts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
open class FilmBoardsScreenshotTest {
    @Before
    fun clock24() {
        Settings.System.putString(RuntimeEnvironment.getApplication().contentResolver, Settings.System.TIME_12_24, "24")
    }

    @Test
    fun film() = capture { Film(FilmUiState(ODYSSEY), "first") }

    @Test
    fun fiMain1() = capture { Film(FilmUiState(ODYSSEY.copy(played = true, position = kotlin.time.Duration.ZERO)), "mark") }

    @Test
    fun fiNew() = capture { Film(FilmUiState(ODYSSEY.copy(position = kotlin.time.Duration.ZERO)), "first") }

    @Test
    fun fiLoad() = capture { Film(FilmUiState(), "first") }

    @get:Rule
    val test = TestName()

    @Composable
    private fun Film(state: FilmUiState, focus: String) = FilmScreen(state, object : FilmActions {}, rememberFocusMemory(focus))

    private fun capture(content: @Composable BoxScope.() -> Unit) {
        registerActivity()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board(content) } }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
            scenario.onActivity { it.window.decorView.captureRoboImage("build/outputs/roborazzi/${javaClass.simpleName}.${test.methodName}.png") }
        }
    }

    companion object {
        val ODYSSEY = FilmDetail(
            id = "film",
            name = "L'Odyssée",
            logo = PICTURE,
            backdrop = PICTURE,
            year = 2026,
            rating = "12",
            runtime = 2.hours + 52.minutes,
            played = false,
            position = 1.hours + 33.seconds,
            overview = "Ulysse, roi d'Ithaque, entreprend un périple périlleux pour regagner son royaume après la guerre de Troie. " +
                "Alors qu'ils traversent la Méditerranée avec ses soldats, ils se retrouvent bientôt à lutter non seulement contre les " +
                "éléments, mais aussi contre une multitude d'obstacles mortels et de créatures mythiques.",
            badges = listOf("4K", "HDR10", "DTS-HD MA 5.1"),
            directors = listOf("Christopher Nolan"),
            cast = listOf(
                "Matt Damon" to "Odysseus", "Tom Holland" to "Telemachus", "Anne Hathaway" to "Penelope", "Robert Pattinson" to "Antinous",
                "Himesh Patel" to "Eurylochus", "Charlize Theron" to "Calypso", "John Leguizamo" to "Eumaeus", "Travis Scott" to "Bard",
                "Corey Hawkins" to "Polybus", "Jarreth J. Merz" to "Leodes",
            ).mapIndexed { i, (name, role) -> PersonEntry("p$i", name, role, PICTURE) },
        )
    }
}

/** The same boards in French, to check that no French text is cut. */
@Config(qualifiers = "fr-$TV_1080P")
class FilmBoardsFrenchScreenshotTest : FilmBoardsScreenshotTest()
