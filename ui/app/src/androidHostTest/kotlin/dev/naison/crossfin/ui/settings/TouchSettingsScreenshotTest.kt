package dev.naison.crossfin.ui.settings

import androidx.compose.runtime.Composable
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.ui.TABLET_LANDSCAPE
import dev.naison.crossfin.ui.TABLET_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.licences.LicenceScreen
import dev.naison.crossfin.ui.licences.LicencesScreen
import dev.naison.crossfin.ui.licences.LicensedProject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Settings on a tablet: one screenshot per board (TbLSettings, TbPSettings), then the categories
 * and windows that have no tablet board, in the orientation where they have the least room.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TouchSettingsScreenshotTest {
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tbLSettings() = captureTouchBoard { Settings(SettingsPage.Playback) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tbPSettings() = captureTouchBoard { Settings(SettingsPage.Playback) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun subtitlesPortrait() = captureTouchBoard { Settings(SettingsPage.Subtitles) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun audioPortrait() = captureTouchBoard { Settings(SettingsPage.Audio) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun homePortrait() = captureTouchBoard { Settings(SettingsPage.Home) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun displayLandscape() = captureTouchBoard { Settings(SettingsPage.Display) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun advancedPortrait() = captureTouchBoard { Settings(SettingsPage.Advanced) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun accountPortrait() = captureTouchBoard { Settings(SettingsPage.Account) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun aboutLandscape() = captureTouchBoard { Settings(SettingsPage.About) }

    /** The longest choices window in landscape, where it is taller than the screen. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun languageWindowLandscape() = captureTouchBoard {
        Settings(SettingsPage.Subtitles) { it.copy(window = SettingWindow.SubtitleLanguage) }
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun colourWindowPortrait() = captureTouchBoard {
        Settings(SettingsPage.Subtitles) { it.copy(window = SettingWindow.TextColour) }
    }

    /** The widest window, 900 board px, in portrait. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun rowsWindowPortrait() = captureTouchBoard {
        Settings(SettingsPage.Home) { it.copy(window = SettingWindow.Rows) }
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun hdrPickPortrait() = captureTouchBoard {
        Settings(SettingsPage.Advanced) { it.copy(hdrWindow = true, hdrPick = HdrSetting.Hdr10) }
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun signOutAskPortrait() = captureTouchBoard {
        Settings(SettingsPage.Account) { it.copy(askSignOut = true) }
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun licencesPortrait() = captureTouchBoard { LicencesScreen(PROJECTS, {}, {}) }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun licencePortrait() = captureTouchBoard { LicenceScreen(PROJECTS[0], {}) }

    @Composable
    private fun Settings(
        page: SettingsPage,
        change: (SettingsUiState) -> SettingsUiState = { it },
    ) =
        SettingsScreen(
            change(
                SettingsUiState(
                    "Alex",
                    "Home",
                    page = page,
                    libraries = LIBRARIES,
                    version = "1.4.0",
                    serverVersion = "10.11.0",
                ),
            ),
            object : SettingsActions {},
        )

    internal companion object {
        val LIBRARIES =
            listOf(
                Library("films", "Films", LibraryKind.Films),
                Library("shows", "TV shows", LibraryKind.Shows),
            )
        val PROJECTS =
            List(30) { i ->
                LicensedProject(
                    "Example library $i",
                    "Apache License 2.0",
                    List(12) { "Licensed under the Apache License, Version 2.0. ".repeat(6) },
                )
            }
    }
}
