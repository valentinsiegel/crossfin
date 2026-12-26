package dev.naison.crossfin.ui

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.ProvideTouch
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.home.HomeActions
import dev.naison.crossfin.ui.home.HomeBoardsScreenshotTest
import dev.naison.crossfin.ui.home.HomeScreen
import dev.naison.crossfin.ui.home.HomeUiState
import dev.naison.crossfin.ui.settings.SettingsActions
import dev.naison.crossfin.ui.settings.SettingsPage
import dev.naison.crossfin.ui.settings.SettingsScreen
import dev.naison.crossfin.ui.settings.SettingsUiState
import dev.naison.crossfin.ui.update.UpdateState
import dev.naison.crossfin.ui.update.UpdateWindow
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A window by touch: it keeps the touches from the screen behind; Back and a tap on the veil close
 * it alone.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TABLET_LANDSCAPE)
class TouchWindowTest {
    private val calls = mutableListOf<String>()

    private val settings =
        object : SettingsActions {
            var state by
                mutableStateOf(SettingsUiState("Alex", "Home", page = SettingsPage.Advanced))

            override fun back() {
                calls += "leave"
            }

            override fun closeUpdateWindow() {
                calls += "closeUpdate"
            }

            override fun closeHdr() {
                calls += "closeHdr"
                state = state.copy(hdrWindow = false)
            }

            override fun closeHdrPick() {
                calls += "closeHdrPick"
                state = state.copy(hdrPick = null)
            }
        }

    @Test(timeout = TEST_TIMEOUT)
    fun aTapOnTheVeilClosesTheWindowAndDoesNotReachTheScreenBehind() =
        show({ SettingsScreen(settings.state, settings) }) { scenario ->
            scenario.tapBack()
            assertEquals("no window: Back at the top left", listOf("leave"), calls)
            calls.clear()
            settings.state = settings.state.copy(hdrWindow = true)
            idle()
            // The title of the window, in its middle: nothing.
            scenario.tap(640, 220)
            assertEquals(emptyList<String>(), calls)
            scenario.tapBack()
            assertEquals(listOf("closeHdr"), calls)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun aTapOnTheVeilDoesNotStopTheDownloadOfAnUpdate() =
        show({ SettingsScreen(settings.state, settings) }) { scenario ->
            settings.state = settings.state.copy(update = UpdateState(window = UpdateWindow.Ask))
            idle()
            scenario.tapBack()
            assertEquals(listOf("closeUpdate"), calls)
            calls.clear()
            settings.state =
                settings.state.copy(update = UpdateState(window = UpdateWindow.Download))
            idle()
            scenario.tapBack()
            assertEquals(emptyList<String>(), calls)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun backGoesFromTheChoicesToTheFormatsThenClosesTheWindow() =
        show({ SettingsScreen(settings.state, settings) }) { scenario ->
            settings.state = settings.state.copy(hdrWindow = true, hdrPick = HdrSetting.Hdr10)
            idle()
            scenario.back()
            scenario.back()
            assertEquals(listOf("closeHdrPick", "closeHdr"), calls)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun backOnHomeClosesTheWindowOfACardAndLeavesOnlyWithoutOne() {
        val content = HomeBoardsScreenshotTest.CONTENT
        var state by
            mutableStateOf(
                HomeUiState(content, holding = content.continueWatching.orEmpty().first()),
            )
        val actions =
            object : HomeActions {
                override fun back() {
                    calls += "close"
                    state = state.copy(holding = null)
                }

                override fun leave() {
                    calls += "leave"
                }
            }
        show({ HomeScreen(state, actions) }) { scenario ->
            scenario.back()
            scenario.back()
            assertEquals(listOf("close", "leave"), calls)
        }
    }

    private fun show(
        content: @Composable () -> Unit,
        test: (ActivityScenario<ComponentActivity>) -> Unit,
    ) {
        registerActivity()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { ProvideTouch(true) { Board { content() } } } }
            idle()
            test(scenario)
        }
    }

    private fun ActivityScenario<ComponentActivity>.back() {
        onActivity { it.onBackPressedDispatcher.onBackPressed() }
        idle()
    }

    /** A tap on the Back button of the screen. */
    private fun ActivityScenario<ComponentActivity>.tapBack() = tap(88, 48)

    /** A tap at ([x], [y]) dp, at density 2. */
    private fun ActivityScenario<ComponentActivity>.tap(x: Int, y: Int) {
        val down = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEach { action ->
            onActivity {
                val event =
                    MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x * 2f, y * 2f, 0)
                it.window.decorView.dispatchTouchEvent(event)
                event.recycle()
            }
            idle()
        }
    }
}
