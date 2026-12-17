package dev.naison.crossfin.ui.design

import android.os.Looper
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.ui.TV_1080P
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/** D-pad navigation through rows, the top bar and buttons, with real key events. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class FocusNavigationTest {
    private var focused: String? = null
    private val clicks = mutableListOf<String>()

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test
    fun rightAndLeftInARow() = screen(rowsScreen()) { press ->
        assertEquals("A0", focused)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals("A2", focused)
        press(KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals("A1", focused)
    }

    @Test
    fun backUpLandsOnTheCardFocusedBefore() = screen(rowsScreen()) { press ->
        repeat(3) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        assertEquals("A3", focused)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals("B", focused?.take(1))
        repeat(4) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        val inSecondRow = focused
        press(KeyEvent.KEYCODE_DPAD_UP)
        assertEquals("A3", focused)
        press(KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals(inSecondRow, focused)
    }

    @Test
    fun okClicksAButton() = screen({
        Button("Try again", { clicks += "Try again" }, Modifier.focusedAtStart())
    }) { press ->
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        press(KeyEvent.KEYCODE_ENTER)
        assertEquals(listOf("Try again", "Try again"), clicks)
    }

    @Test
    fun tabsScrollWithTheFocus() = screen({
        TopBar("21:47", tabs = TABS, tabFocus = focusAtStart(), onTab = { clicks += TABS[it] }, onSearch = { clicks += "Search" }, onSettings = {})
    }) { press ->
        repeat(TABS.size - 1) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(TABS.last()), clicks)
    }

    @Test
    fun focusOnSelectedTab() = screen({
        TopBar("21:47", tabs = TABS, selectedTab = TABS.lastIndex, tabFocus = focusAtStart(), onTab = { clicks += TABS[it] }, onSearch = { clicks += "Search" }, onSettings = { clicks += "Settings" })
    }) { press ->
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf(TABS.last()), clicks)
    }

    private fun rowsScreen(): @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(56.bp)) {
            listOf("A", "B").forEach { row ->
                TitledRow(row, (0 until 12).map { "$row$it" }, { it }) { id ->
                    PosterCard(
                        id, null, ImageKind.Film, {},
                        Modifier.onFocusChanged { if (it.isFocused) focused = id }
                            .then(if (id == "A0") Modifier.focusedAtStart() else Modifier),
                    )
                }
            }
        }
    }

    private fun screen(content: @Composable () -> Unit, test: ((Int) -> Unit) -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board { content() } } }
            idle()
            test { code ->
                scenario.onActivity {
                    it.window.decorView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
                    it.window.decorView.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
                }
                idle()
            }
        }
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
}

private val TABS = listOf(
    "Films", "Séries", "Animés", "True crime", "Documentaires", "Concerts", "Enfants", "Stand-up",
    "Courts métrages", "Classiques", "Sport", "Musique",
)
