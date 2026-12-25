package dev.naison.crossfin.ui.design

import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Windows, player menus, toasts, the spinner and the full-screen error. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class OverlayScreenshotTest {
    /** The boards' clock reads 21:47; Robolectric's TV is on 12-hour unless told. */
    @Before
    fun clock24() {
        Settings.System.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.System.TIME_12_24,
            "24",
        )
    }

    /** Board ExitAsk. */
    @Test(timeout = TEST_TIMEOUT)
    fun exitWindow() = captureBoard {
        TopBar(
            tabs = listOf("Films", "Séries", "Animés", "True crime"),
            onSearch = {},
            onSettings = {},
        )
        ExitWindow({}, {})
    }

    /** Board SdHoldProg: the held card keeps a white outline behind the window. */
    @Test(timeout = TEST_TIMEOUT)
    fun episodeInProgress() = captureBoard {
        EpisodeCard(
            "10 · Girl Fight",
            "22 min",
            PICTURE,
            {},
            Modifier.offset(x = 436.bp, y = 616.bp),
            progress = 0.42f,
            selected = true,
        )
        EpisodeActionsWindow("S4 E10 · Girl Fight", EpisodeState.InProgress, {}, resumeAt = "9:14")
    }

    /** Board SdHoldNew. */
    @Test(timeout = TEST_TIMEOUT)
    fun episodeNotWatched() = captureBoard {
        EpisodeActionsWindow("S4 E11 · LAXmas", EpisodeState.NotWatched, {})
    }

    /** Board SdHoldSeen. */
    @Test(timeout = TEST_TIMEOUT)
    fun episodeWatched() = captureBoard {
        EpisodeActionsWindow("S4 E9 · Thanksgiving IV", EpisodeState.Watched, {})
    }

    /** Boards MenuAudio, PlSubsOff and PlMore2, side by side. Only one line can have the focus. */
    @Test(timeout = TEST_TIMEOUT)
    fun menus() = captureBoard {
        Row(
            Modifier.align(Alignment.BottomEnd).offset(x = (-96).bp, y = (-126).bp),
            horizontalArrangement = Arrangement.spacedBy(40.bp),
            verticalAlignment = Alignment.Bottom,
        ) {
            MenuPanel("Audio") {
                MenuRow(
                    "English",
                    {},
                    Modifier.focusedAtStart(),
                    icon = Icons.Check,
                    detail = "Dolby Digital+ 5.1",
                    selected = true,
                )
            }
            MenuPanel("Subtitles") {
                MenuRow("Off", {}, icon = Icons.Check, selected = true)
                MenuRow("English", {}, detail = "SRT · External")
                MenuRow("French", {}, detail = "SRT · External")
                MenuDivider()
                MenuRow("Subtitle delay", {}, detail = "0 ms", arrow = true, enabled = false)
            }
            MenuPanel("Playback options") {
                MenuRow("Speed", {}, detail = "1×", arrow = true)
                MenuRow("Quality", {}, detail = "Auto", arrow = true)
                MenuRow("Playback statistics", {}, detail = "Off")
            }
        }
    }

    /**
     * Board PlAudioMany: wide menu, long names cut, focus on a line that is not the current one.
     */
    @Test(timeout = TEST_TIMEOUT)
    fun wideMenu() = captureBoard {
        MenuPanel(
            "Audio",
            Modifier.align(Alignment.BottomEnd).offset(x = (-367).bp, y = (-126).bp),
            width = MenuWidth.Wide,
        ) {
            MenuRow(
                "English",
                {},
                icon = Icons.Check,
                detail = "Dolby Digital+ 7.1",
                selected = true,
            )
            MenuRow(
                "Commentary by Dr. Cornel West, and Ken Wilber",
                {},
                Modifier.focusedAtStart(),
                detail = "English · Dolby Digital Stereo",
            )
            MenuRow(
                "Commentary by Todd McCarthy, John Powers, and David Thomson",
                {},
                detail = "English · Dolby Digital Stereo",
            )
        }
    }

    /** Boards ErrToast (bottom), PlToastTrack (top) and ToastOk. */
    @Test(timeout = TEST_TIMEOUT)
    fun toasts() = captureBoard {
        ToastHost(
            remember {
                ToastState().apply {
                    show(
                        ToastData("Can’t mark as watched", "The server did not answer. Try again."),
                    )
                }
            },
        )
        ToastHost(
            remember {
                ToastState().apply {
                    show(ToastData("Can’t change the audio", "The previous track keeps playing."))
                }
            },
            ToastPosition.Top,
        )
        Toast(
            ToastData("Image cache cleared", "212 MB freed.", ToastKind.Confirmation),
            Modifier.align(Alignment.Center),
        )
    }

    /** Boards PlBuffer and SignAddrWait: spinner, and the wait line of a form. */
    @Test(timeout = TEST_TIMEOUT)
    fun waiting() = captureBoard {
        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(48.bp),
        ) {
            Spinner()
            FormWaiting("Connecting to 192.168.1.20…")
        }
    }

    /** Board ShErr1. */
    @Test(timeout = TEST_TIMEOUT) fun serverError() = captureBoard { ServerError({}, {}) }
}
