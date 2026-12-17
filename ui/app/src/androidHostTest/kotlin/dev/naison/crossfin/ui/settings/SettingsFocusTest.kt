package dev.naison.crossfin.ui.settings

import android.os.Looper
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.home.TIMEOUT
import dev.naison.crossfin.ui.rememberFocusMemory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** Settings › Account with real key events (board NavWin: Back closes a window). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class SettingsFocusTest {
    private var asks = 0
    private val actions = object : SettingsActions {
        var state by mutableStateOf(SettingsUiState("Alex", "Home"))

        override fun signOut() {
            asks++
            state = state.copy(askSignOut = true)
        }

        override fun cancelSignOut() {
            state = state.copy(askSignOut = false)
        }
    }

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TIMEOUT)
    fun backClosesTheSignOutWindowAndTheFocusComesBackToSignOut() {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board { SettingsScreen(actions.state, actions, {}, rememberFocusMemory("sign-out")) } } }
            idle()
            fun press(code: Int) {
                scenario.onActivity { it.window.decorView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code)) }
                idle()
                scenario.onActivity { it.window.decorView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code)) }
                idle()
            }
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertTrue(actions.state.askSignOut)
            press(KeyEvent.KEYCODE_BACK)
            assertFalse(actions.state.askSignOut)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals("OK on Sign out again", 2, asks)
        }
    }
}

private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
