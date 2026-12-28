package dev.naison.crossfin.ui.film

import android.provider.Settings
import androidx.compose.runtime.Composable
import dev.naison.crossfin.ui.PHONE_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.film.FilmBoardsScreenshotTest.Companion.ODYSSEY
import kotlin.time.Duration
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The film detail on a phone (PhFilm1), and its other states. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_PORTRAIT)
class PhoneFilmScreenshotTest {
    @Before
    fun clock24() {
        Settings.System.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.System.TIME_12_24,
            "24",
        )
    }

    @Test(timeout = TEST_TIMEOUT) fun phFilm1() = captureTouchBoard { Film(FilmUiState(ODYSSEY)) }

    @Test(timeout = TEST_TIMEOUT)
    fun watched() = captureTouchBoard {
        Film(FilmUiState(ODYSSEY.copy(watched = true, position = Duration.ZERO)))
    }

    /** The title in place of the logo. */
    @Test(timeout = TEST_TIMEOUT)
    fun noLogo() = captureTouchBoard { Film(FilmUiState(ODYSSEY.copy(logo = null))) }

    @Test(timeout = TEST_TIMEOUT) fun loading() = captureTouchBoard { Film(FilmUiState()) }

    @Composable private fun Film(state: FilmUiState) = FilmScreen(state, object : FilmActions {})
}
