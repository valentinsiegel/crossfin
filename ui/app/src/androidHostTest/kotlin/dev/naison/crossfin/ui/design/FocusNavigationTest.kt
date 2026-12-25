package dev.naison.crossfin.ui.design

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.idle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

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
        // The clock in 24-hour format, as on the boards: its width sets where the tabs end.
        Settings.System.putString(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.System.TIME_12_24,
            "24",
        )
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun rightAndLeftInARow() =
        screen(rowsScreen()) { press ->
            assertEquals("A0", focused)
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            assertEquals("A2", focused)
            press(KeyEvent.KEYCODE_DPAD_LEFT)
            assertEquals("A1", focused)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun backUpLandsOnTheCardFocusedBefore() =
        screen(rowsScreen()) { press ->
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

    @Test(timeout = TEST_TIMEOUT)
    fun okClicksAButton() =
        screen({
            Button("Try again", { clicks += "Try again" }, Modifier.focusedAtStart())
        }) { press ->
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            press(KeyEvent.KEYCODE_ENTER)
            assertEquals(listOf("Try again", "Try again"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun tabsScrollWithTheFocus() =
        screen({
            TopBar(
                tabs = TABS,
                tabFocus = focusAtStart(),
                onTab = { clicks += TABS[it] },
                onSearch = { clicks += "Search" },
                onSettings = {},
            )
        }) { press ->
            repeat(TABS.size - 1) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf(TABS.last()), clicks)
            // Scrolled: the focused last tab (white fill) sits at the strip's right edge, where the
            // unscrolled strip shows an unfocused tab.
            assertEquals(Color.WHITE, pixel(1520, 83))
        }

    @Test(timeout = TEST_TIMEOUT)
    fun focusOnSelectedTab() =
        screen({
            TopBar(
                tabs = TABS,
                selectedTab = TABS.lastIndex,
                tabFocus = focusAtStart(),
                onTab = { clicks += TABS[it] },
                onSearch = { clicks += "Search" },
                onSettings = { clicks += "Settings" },
            )
        }) { press ->
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf(TABS.last()), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun focusSkipsUnavailableButtons() =
        screen({
            Row {
                Button("One", { clicks += "One" }, Modifier.focusedAtStart())
                Button("Two", { clicks += "Two" }, enabled = false)
                Button("Three", { clicks += "Three" })
            }
        }) { press ->
            press(KeyEvent.KEYCODE_DPAD_RIGHT)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("Three"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun windowKeepsTheFocus() =
        screen({
            Box(Modifier.fillMaxSize()) {
                Button("Behind", { clicks += "Behind" }, Modifier.align(Alignment.CenterStart))
                ExitWindow({ clicks += "Leave" }, { clicks += "Cancel" })
            }
        }) { press ->
            listOf(
                    KeyEvent.KEYCODE_DPAD_LEFT,
                    KeyEvent.KEYCODE_DPAD_LEFT,
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_DPAD_DOWN,
                )
                .forEach { press(it) }
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("Cancel"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun holdingOkOpensTheWindowAndClicksNothingElse() =
        screen({
            var open by remember { mutableStateOf(false) }
            EpisodeCard(
                "10 · Girl Fight",
                "22 min",
                null,
                { clicks += "card" },
                Modifier.focusedAtStart(),
                onLongClick = { open = true },
            )
            if (open)
                EpisodeActionsWindow(
                    "S4 E10 · Girl Fight",
                    EpisodeState.InProgress,
                    { clicks += it.name },
                    resumeAt = "9:14",
                )
        }) {
            down(KeyEvent.KEYCODE_DPAD_CENTER)
            Thread.sleep(LONG_PRESS_WAIT_MILLIS) // the long press timer runs on the real clock
            idle()
            (1..5).forEach { down(KeyEvent.KEYCODE_DPAD_CENTER, repeat = it) }
            up(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(emptyList<String>(), clicks)
            press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("Resume"), clicks)
        }

    @Test(timeout = TEST_TIMEOUT)
    fun toastHidesAfterThreeSeconds() {
        val toasts = ToastState()
        var shown = false
        screen({
            Box(Modifier.fillMaxSize()) {
                ToastHost(toasts)
                shown = toasts.current != null
            }
        }) {
            toasts.show(ToastData("Can’t mark as watched", "The server did not answer. Try again."))
            idle()
            assertTrue(shown)
            repeat(3) { idle() }
            idle()
            assertFalse(shown)
        }
    }

    private fun rowsScreen(): @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(56.bp)) {
            listOf("A", "B").forEach { row ->
                TitledRow(row, (0 until 12).map { "$row$it" }, { it }) { id ->
                    PosterCard(
                        id,
                        null,
                        ImageKind.Film,
                        {},
                        Modifier.onFocusChanged { if (it.isFocused) focused = id }
                            .then(if (id == "A0") Modifier.focusedAtStart() else Modifier),
                    )
                }
            }
        }
    }

    /** Sends key events to the activity's window, then lets the UI settle. */
    private inner class Remote(private val scenario: ActivityScenario<ComponentActivity>) {
        fun press(code: Int) {
            down(code)
            up(code)
        }

        /** Colour of the screen at ([x], [y]) in board px. */
        fun pixel(x: Int, y: Int): Int {
            var color = 0
            scenario.onActivity {
                val view = it.window.decorView
                val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                color = bitmap.getPixel(x, y)
                bitmap.recycle()
            }
            return color
        }

        fun down(code: Int, repeat: Int = 0) =
            send(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, code, repeat))

        fun up(code: Int) = send(KeyEvent(KeyEvent.ACTION_UP, code))

        private fun send(event: KeyEvent) {
            scenario.onActivity { it.window.decorView.dispatchKeyEvent(event) }
            idle()
        }
    }

    private fun screen(content: @Composable () -> Unit, test: Remote.((Int) -> Unit) -> Unit) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { Board { content() } } }
            idle()
            val remote = Remote(scenario)
            remote.test(remote::press)
        }
    }
}

/** Longer than the system long press timeout (500 ms). */
private const val LONG_PRESS_WAIT_MILLIS = 700L

private val TABS =
    listOf(
        "Films",
        "Séries",
        "Animés",
        "True crime",
        "Documentaires",
        "Concerts",
        "Enfants",
        "Stand-up",
        "Courts métrages",
        "Classiques",
        "Sport",
        "Musique",
    )
