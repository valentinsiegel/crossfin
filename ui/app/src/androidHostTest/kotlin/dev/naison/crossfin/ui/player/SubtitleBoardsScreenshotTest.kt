package dev.naison.crossfin.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import dev.naison.crossfin.core.SubtitleBackground
import dev.naison.crossfin.core.SubtitleColour
import dev.naison.crossfin.core.SubtitlePosition
import dev.naison.crossfin.core.SubtitleSettings
import dev.naison.crossfin.core.SubtitleSize
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.captureBoard
import dev.naison.crossfin.ui.settings.LanguageWindow
import dev.naison.crossfin.ui.settings.SettingWindow
import dev.naison.crossfin.ui.settings.SettingsActions
import dev.naison.crossfin.ui.settings.SettingsUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The subtitle looks (boards SubSizes, SubColours, SubBackgrounds) on a light grey, and the preview
 * in Settings.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class SubtitleBoardsScreenshotTest {
    @Test fun subSizes() = capture(SubtitleSize.entries.map { SubtitleSettings(size = it) })

    @Test fun subColours() = capture(SubtitleColour.entries.map { SubtitleSettings(colour = it) })

    @Test
    fun subBackgrounds() =
        capture(SubtitleBackground.entries.map { SubtitleSettings(background = it) })

    @Test
    fun setSubsSize() =
        window(SettingWindow.TextSize, SubtitleSettings(size = SubtitleSize.ExtraLarge))

    @Test
    fun setSubsBg() =
        window(SettingWindow.Background, SubtitleSettings(background = SubtitleBackground.Light))

    @Test
    fun setSubsColour() =
        window(SettingWindow.TextColour, SubtitleSettings(colour = SubtitleColour.Yellow))

    @Test fun setSubsPos() = window(SettingWindow.Position, SubtitleSettings())

    @Test
    fun setSubsPosMid() =
        window(SettingWindow.Position, SubtitleSettings(position = SubtitlePosition.Middle))

    @Test
    fun setSubsPosHigh() =
        window(
            SettingWindow.Position,
            SubtitleSettings(
                size = SubtitleSize.ExtraLarge,
                background = SubtitleBackground.Light,
                position = SubtitlePosition.High,
            ),
        )

    private fun capture(looks: List<SubtitleSettings>) = captureBoard {
        Column(
            Modifier.fillMaxSize().background(Color(0xFFB0B8C0)),
            Arrangement.spacedBy(40.bp, Alignment.CenterVertically),
            Alignment.CenterHorizontally,
        ) {
            looks.forEach { Look(it) }
        }
    }

    @Composable
    private fun Look(look: SubtitleSettings) =
        SubtitleText(
            "We should have left before the storm.\nNow there is no way back.",
            subtitleTextSize(look.size).toFloat(),
            look.colour,
            look.background,
        )

    private fun window(window: SettingWindow.SubtitlesAudio, look: SubtitleSettings) =
        captureBoard {
            LanguageWindow(
                window,
                SettingsUiState("Alex", "Home", subtitles = look),
                object : SettingsActions {},
            )
        }
}
