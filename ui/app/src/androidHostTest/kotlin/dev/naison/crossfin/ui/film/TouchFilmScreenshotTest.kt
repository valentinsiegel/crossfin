package dev.naison.crossfin.ui.film

import android.provider.Settings
import androidx.compose.runtime.Composable
import dev.naison.crossfin.ui.TABLET_LANDSCAPE
import dev.naison.crossfin.ui.TABLET_PORTRAIT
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

/** One screenshot per tablet board of the film detail (TbLFilm, TbPFilm), and its other states. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TouchFilmScreenshotTest {
    @Before
    fun clock24() {
        Settings.System.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.System.TIME_12_24,
            "24",
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLFilm() = captureTouchBoard { Film(FilmUiState(ODYSSEY)) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPFilm() = captureTouchBoard { Film(FilmUiState(ODYSSEY)) }

    /** Watched: Play and "Mark as unwatched". */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLFilmWatched() = captureTouchBoard {
        Film(FilmUiState(ODYSSEY.copy(watched = true, position = Duration.ZERO)))
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLFilmLoad() = captureTouchBoard { Film(FilmUiState()) }

    /** Opened from a card that knows all but the labels, the director, the cast and the buttons. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPFilmLoadKnown() = captureTouchBoard {
        Film(
            FilmUiState(
                ODYSSEY.copy(
                    logo = null,
                    badges = emptyList(),
                    directors = emptyList(),
                    cast = emptyList(),
                    complete = false,
                    watchKnown = false,
                ),
            ),
        )
    }

    @Composable private fun Film(state: FilmUiState) = FilmScreen(state, object : FilmActions {})
}
