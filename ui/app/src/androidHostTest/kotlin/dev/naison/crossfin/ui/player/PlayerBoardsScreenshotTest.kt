package dev.naison.crossfin.ui.player

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import com.github.takahirom.roborazzi.captureRoboImage
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.PICTURE
import dev.naison.crossfin.ui.design.registerActivity
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** One screenshot per player board of part 1, the controls over black, with the boards' example texts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
open class PlayerBoardsScreenshotTest {
    @Test
    fun plPlaying() = capture(PLAYING.copy(controls = false))

    @Test
    fun plControls() = capture(PLAYING)

    @Test
    fun playerPaused() = capture(PLAYING.copy(playing = false))

    @Test
    fun plFocusSubs() = capture(PLAYING.copy(playing = false), focusMoves = 4)

    @Test
    fun plFilm() = capture(FILM)

    @Test
    fun plLoad2() = capture(PlayerUiState(title = PLAYING.title, backdrop = PICTURE))

    @Test
    fun plBuffer() = capture(PLAYING.copy(controls = false, buffering = true))

    @Test
    fun menuAudio() = capture(PLAYING.copy(menu = PlayerMenu.Audio, audio = listOf(TrackOption(1, "English", null, "Dolby Digital+ 5.1")), audioIndex = 1))

    @Test
    fun plAudioMany() = capture(
        FILM.copy(
            menu = PlayerMenu.Audio,
            audioIndex = 1,
            audio = listOf(TrackOption(1, "English", null, "Dolby Digital+ 7.1")) + listOf(
                "Commentary by Dr. Cornel West, and Ken Wilber",
                "Commentary by Todd McCarthy, John Powers, and David Thomson",
                "Commentary by Carrie-Anne Moss, Zach Staenberg, and John Gaeta",
                "Commentary by Don Davis with Music-Only Track",
            ).mapIndexed { i, name -> TrackOption(i + 2, name, "English", "Dolby Digital Stereo") },
        ),
    )

    @Test
    fun menu1() = capture(PLAYING.copy(menu = PlayerMenu.Subtitles, subtitleIndex = 3))

    @Test
    fun plSubsOff() = capture(PLAYING.copy(menu = PlayerMenu.Subtitles, subtitleIndex = null))

    @Test
    fun plSubsLong() = capture(
        FILM.copy(
            menu = PlayerMenu.Subtitles,
            subtitleIndex = 16,
            subtitles = LANGUAGES.mapIndexed { i, name -> TrackOption(i, name, null, "SRT") },
        ),
    )

    @Test
    fun plToastTrack() = capture(PLAYING.copy(failedTrack = PlayerMenu.Audio))

    @get:Rule
    val test = TestName()

    private fun capture(state: PlayerUiState, focusMoves: Int = 0) {
        registerActivity()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board { PlayerScreen(state, object : PlayerActions {}) } } }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            repeat(focusMoves) {
                scenario.onActivity { it.window.decorView.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DPAD_RIGHT)) }
                scenario.onActivity { it.window.decorView.dispatchKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_DPAD_RIGHT)) }
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
            }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            scenario.onActivity { it.window.decorView.captureRoboImage("build/outputs/roborazzi/${javaClass.simpleName}.${test.methodName}.png") }
        }
    }

    companion object {
        val PLAYING = PlayerUiState(
            title = PlayerTitle("Black Sails", "VI.", 1, 6),
            loading = false,
            playing = true,
            controls = true,
            position = 17.minutes + 20.seconds,
            duration = 55.minutes + 45.seconds,
            audio = listOf(TrackOption(1, "English", null, "Dolby Digital+ 5.1")),
            audioIndex = 1,
            subtitles = listOf(TrackOption(2, "English", null, "SRT", external = true), TrackOption(3, "French", null, "SRT", external = true)),
            episode = true,
            previous = neighbour("e5"),
            next = neighbour("e7"),
        )

        val FILM = PLAYING.copy(
            title = PlayerTitle("Matrix", year = 1999),
            playing = false,
            position = 16.minutes + 47.seconds,
            duration = 2.hours + 16.minutes + 18.seconds,
            episode = false,
            previous = null,
            next = null,
        )

        /** Board PlSubsLong: 44 tracks, French the 18th line with "Off". */
        val LANGUAGES = listOf(
            "Arabic", "Bulgarian", "Chinese", "Croatian", "Czech", "Danish", "Dutch (Belgium)", "English", "English (SDH)", "Spanish (Spain)",
            "Spanish (Latin America)", "Danish (Forced)", "Dutch", "Estonian", "Finnish", "French (Canada)", "French", "German", "Hebrew",
            "Hungarian", "Icelandic", "Indonesian", "Italian", "Japanese", "Korean", "Latvian", "Lithuanian", "Malay", "Norwegian", "Polish",
            "Portuguese", "Portuguese (Brazil)", "Romanian", "Russian", "Serbian", "Slovak", "Slovenian", "Swedish", "Tamil", "Telugu", "Thai",
            "Turkish", "Ukrainian", "Vietnamese",
        )
    }
}

/** The same boards in French, to check that no French text is cut. */
@Config(qualifiers = "fr-$TV_1080P")
class PlayerBoardsFrenchScreenshotTest : PlayerBoardsScreenshotTest()
