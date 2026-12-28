package dev.naison.crossfin.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.ui.PHONE_PORTRAIT
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.design.captureTouchBoard
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.licences.LicenceScreen
import dev.naison.crossfin.ui.licences.LicencesScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Settings on a phone (PhSet1, PhSet1Cat, PhSetWin), its categories and its windows. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_PORTRAIT)
class PhoneSettingsScreenshotTest {
    @Test(timeout = TEST_TIMEOUT)
    fun phSet1() = captureTouchBoard { Settings(SettingsPage.Playback) }

    @Test(timeout = TEST_TIMEOUT)
    fun phSet1Cat() =
        captureTouchBoard({ openCategory(SettingsPage.Playback) }) {
            Settings(SettingsPage.Playback)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun subtitles() =
        captureTouchBoard({ openCategory(SettingsPage.Subtitles) }) {
            Settings(SettingsPage.Subtitles)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun home() =
        captureTouchBoard({ openCategory(SettingsPage.Home) }) { Settings(SettingsPage.Home) }

    @Test(timeout = TEST_TIMEOUT)
    fun display() =
        captureTouchBoard({ openCategory(SettingsPage.Display) }) { Settings(SettingsPage.Display) }

    @Test(timeout = TEST_TIMEOUT)
    fun advanced() =
        captureTouchBoard({ openCategory(SettingsPage.Advanced) }) {
            Settings(SettingsPage.Advanced)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun account() =
        captureTouchBoard({ openCategory(SettingsPage.Account) }) { Settings(SettingsPage.Account) }

    @Test(timeout = TEST_TIMEOUT)
    fun about() =
        captureTouchBoard({ openCategory(SettingsPage.About) }) { Settings(SettingsPage.About) }

    @Test(timeout = TEST_TIMEOUT)
    fun phSetWin() = captureTouchBoard {
        Settings(SettingsPage.Playback) { it.copy(window = SettingWindow.StillWatching) }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun languageWindow() = captureTouchBoard {
        Settings(SettingsPage.Subtitles) { it.copy(window = SettingWindow.SubtitleLanguage) }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun colourWindow() = captureTouchBoard {
        Settings(SettingsPage.Subtitles) { it.copy(window = SettingWindow.TextColour) }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun rowsWindow() = captureTouchBoard {
        Settings(SettingsPage.Home) { it.copy(window = SettingWindow.Rows) }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun hdrPick() = captureTouchBoard {
        Settings(SettingsPage.Advanced) { it.copy(hdrWindow = true, hdrPick = HdrSetting.Hdr10) }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun signOutAsk() = captureTouchBoard {
        Settings(SettingsPage.Account) { it.copy(askSignOut = true) }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun licences() = captureTouchBoard {
        LicencesScreen(TouchSettingsScreenshotTest.PROJECTS, {}, {})
    }

    @Test(timeout = TEST_TIMEOUT)
    fun licence() = captureTouchBoard { LicenceScreen(TouchSettingsScreenshotTest.PROJECTS[0], {}) }

    private fun ActivityScenario<ComponentActivity>.openCategory(page: SettingsPage) =
        tap(180, 76 + 28 + 56 * page.ordinal)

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
                    libraries = TouchSettingsScreenshotTest.LIBRARIES,
                    version = "1.4.0",
                    serverVersion = "10.11.0",
                ),
            ),
            object : SettingsActions {},
        )
}
