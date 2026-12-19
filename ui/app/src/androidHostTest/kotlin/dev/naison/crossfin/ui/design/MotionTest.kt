package dev.naison.crossfin.ui.design

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.screenChange
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration

/**
 * The animations of each level on the test clock (no real time passes). Each one is compared with
 * the same scene at [Motion.None], which every other test of the app uses: while it plays the
 * picture differs, once its time from the table in Motion.kt is over it is the same. Keys pressed
 * meanwhile act at once.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class MotionTest {
    private var focusedCard = -1
    private var clicks = 0
    private var open by mutableStateOf(false)
    private val secondCard = FocusRequester()

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @After
    fun tearDown() {
        HeldKey.held = false
        Keys.reset()
        Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theLevelFollowsTheSettingAtOnceAndIsNoneWhenTheTvScaleIs0() {
        var seen: Motion? = null
        var setting by mutableStateOf(Animations.Normal)
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { ProvideMotion(setting) { seen = LocalMotion.current } } }
            idle(FRAME)
            assertEquals(Motion.Normal, seen)
            setting = Animations.Minimal
            idle(FRAME)
            assertEquals(Motion.Minimal, seen)
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
            idle(FRAME)
            assertEquals("TV scale 0, whatever the setting", Motion.None, seen)
            setting = Animations.Normal
            idle(FRAME)
            assertEquals(Motion.None, seen)
            Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            idle(FRAME)
            assertEquals(Motion.Normal, seen)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun focusGlidesAtNormalAndEndsAsWithoutAnimation() {
        val before = picture(null, { Cards() }) { }
        val still = picture(null, { Cards() }) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        Tv(Motion.Normal) { Cards() }.use { tv ->
            tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
            assertEquals("Focus moves at once", 1, focusedCard)
            tv.wait(AnFocus.NORMAL / 2)
            assertBetween(before, still, tv.picture())
            tv.wait(AnFocus.NORMAL / 2 + 40)
            assertTrue(still.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aFocusTheAppGivesShowsAtOnceAtNormal() {
        val still = picture(null, { Cards() }) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        Tv(Motion.Normal) { Cards() }.use { tv ->
            secondCard.requestFocus()
            tv.wait(2 * FRAME)
            assertEquals(1, focusedCard)
            assertTrue(still.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun focusChangesAtOnceAtMinimal() {
        val still = picture(null, { Cards() }) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        Tv(Motion.Minimal) { Cards() }.use { tv ->
            tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
            tv.wait(2 * FRAME)
            assertTrue(still.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aKeyDuringTheGlideMovesTheFocusAtOnce() {
        val still = picture(null, { Cards() }) { repeat(2) { press(KeyEvent.KEYCODE_DPAD_RIGHT) } }
        Tv(Motion.Normal) { Cards() }.use { tv ->
            tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
            tv.wait(50)
            tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
            assertEquals(2, focusedCard)
            tv.wait(AnFocus.NORMAL + 40)
            assertTrue(still.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aHeldKeyMovesTheFocusWithNoAnimation() {
        val still = picture(null, { Cards() }) { repeat(2) { press(KeyEvent.KEYCODE_DPAD_RIGHT) } }
        Tv(Motion.Normal) { Cards() }.use { tv ->
            tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)
            tv.wait(500)
            tv.key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, repeat = 1)
            assertEquals(2, focusedCard)
            tv.wait(2 * FRAME)
            assertTrue(still.sameAs(tv.picture()))
            tv.key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theTabPillGlidesAtNormal() {
        val before = picture(null, { Tabs() }) { }
        val still = picture(null, { Tabs() }) { press(KeyEvent.KEYCODE_DPAD_RIGHT) }
        Tv(Motion.Normal) { Tabs() }.use { tv ->
            tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
            tv.wait(AnTabFocus.NORMAL - 40)
            assertBetween(before, still, tv.picture())
            tv.wait(80)
            assertTrue(still.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun okShrinksTheElementThenActsAtNormal() = Tv(Motion.Normal) { OneButton() }.use { tv ->
        tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
        tv.wait(AnPress.NORMAL_DOWN)
        assertEquals("Not during the press", 0, clicks)
        tv.wait(AnPress.NORMAL_UP + 40)
        assertEquals(1, clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aSecondOkDuringThePressActsAtOnceAndStartsNoNewPress() = Tv(Motion.Normal) { OneButton() }.use { tv ->
        tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
        tv.wait(30)
        tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals("The first press is cut and acts", 1, clicks)
        tv.wait(AnPress.NORMAL_DOWN + AnPress.NORMAL_UP + 40)
        assertEquals(1, clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun backDuringThePressActsAtOnceAndGoesNowhereElse() {
        var backs = 0
        Tv(Motion.Normal) {
            NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = { backs++ })
            OneButton()
        }.use { tv ->
            tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
            tv.wait(30)
            tv.press(KeyEvent.KEYCODE_BACK)
            assertEquals(1, clicks)
            tv.wait(AnPress.NORMAL_DOWN + AnPress.NORMAL_UP + 40)
            assertEquals(1, clicks)
            assertEquals("Back only cut the press", 0, backs)
            tv.press(KeyEvent.KEYCODE_BACK)
            assertEquals(1, backs)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun anArrowDuringThePressActsAtOnceAndDoesNotMoveTheFocus() = Tv(Motion.Normal) { Cards() }.use { tv ->
        tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
        tv.wait(30)
        tv.press(KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(1, clicks)
        tv.wait(AnPress.NORMAL_DOWN + AnPress.NORMAL_UP + 40)
        assertEquals(1, clicks)
        assertEquals(0, focusedCard)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun okActsAtOnceAtMinimal() = Tv(Motion.Minimal) { OneButton() }.use { tv ->
        tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(1, clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aWindowGrowsInAndOutAtNormal() = window(Motion.Normal, AnWin.NORMAL_IN, AnWin.NORMAL_OUT)

    @Test(timeout = TEST_TIMEOUT)
    fun aWindowFadesInAndOutAtMinimal() = window(Motion.Minimal, AnWin.MINIMAL, AnWin.MINIMAL)

    @Test(timeout = TEST_TIMEOUT)
    fun backAndOkWorkWhileAWindowOpens() {
        val closed = picture(null, { WithWindow() }) { }
        Tv(Motion.Normal) { WithWindow() }.use { tv ->
            open = true
            tv.wait(60)
            tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
            tv.wait(AnPress.NORMAL_DOWN + AnPress.NORMAL_UP + 40)
            assertEquals("OK on the window's focused button", 1, clicks)
            open = false
            tv.wait(FRAME)
            open = true
            tv.wait(60)
            tv.press(KeyEvent.KEYCODE_BACK)
            assertFalse("Back closes it at once", open)
            tv.wait(AnWin.NORMAL_OUT + 40)
            assertTrue(closed.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aWindowOpenedAgainWhileItClosesTakesTheFocus() = Tv(Motion.Normal) { WithWindow() }.use { tv ->
        open = true
        tv.wait(AnWin.NORMAL_IN + 40)
        tv.press(KeyEvent.KEYCODE_BACK)
        assertFalse(open)
        tv.wait(AnWin.NORMAL_OUT / 3)
        open = true
        tv.wait(AnWin.NORMAL_IN + 40)
        tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
        tv.wait(AnPress.NORMAL_DOWN + AnPress.NORMAL_UP + 40)
        assertEquals("OK on the window's button, not on the one under it", 1, clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theFocusComesBackToTheOpenerAfterAWindowClosesAtNormal() = Tv(Motion.Normal) { WithWindow() }.use { tv ->
        tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
        tv.wait(AnPress.NORMAL_DOWN + AnPress.NORMAL_UP + AnWin.NORMAL_IN + 40)
        assertTrue(open)
        tv.press(KeyEvent.KEYCODE_BACK)
        tv.wait(AnWin.NORMAL_OUT + 40)
        tv.press(KeyEvent.KEYCODE_DPAD_CENTER)
        tv.wait(AnPress.NORMAL_DOWN + AnPress.NORMAL_UP + 40)
        assertTrue("OK on the opener opens the window again", open)
        assertEquals(0, clicks)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aToastThatReplacesAnotherStaysItsFullTime() {
        val empty = picture(null, { Toasts(ToastState()) }) { }
        val toasts = ToastState()
        Tv(Motion.Normal) { Toasts(toasts) }.use { tv ->
            toasts.show(TOAST)
            tv.wait(AnToast.NORMAL_IN + 1000)
            toasts.show(ToastData("Can't play this episode", "Playback did not start."))
            tv.wait(AnToast.STAY - 40)
            assertFalse("No fade in: its 3 s start at once", empty.sameAs(tv.picture()))
            tv.wait(40 + AnToast.NORMAL_OUT + 100)
            assertTrue(empty.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aToastRisesInStaysAndFadesOutAtNormal() {
        val empty = picture(null, { Toasts(ToastState()) }) { }
        val still = ToastState()
        val shown = picture(null, { Toasts(still) }) { still.show(TOAST); wait(FRAME) }
        val toasts = ToastState()
        Tv(Motion.Normal) { Toasts(toasts) }.use { tv ->
            toasts.show(TOAST)
            tv.wait(AnToast.NORMAL_IN / 2)
            assertFalse(shown.sameAs(tv.picture()))
            tv.wait(AnToast.NORMAL_IN)
            assertTrue(shown.sameAs(tv.picture()))
            tv.wait(AnToast.STAY - 40)
            assertTrue("It stays", shown.sameAs(tv.picture()))
            tv.wait(40 + AnToast.NORMAL_OUT / 2)
            assertFalse(shown.sameAs(tv.picture()) || empty.sameAs(tv.picture()))
            tv.wait(AnToast.NORMAL_OUT)
            assertTrue(empty.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aToastShowsForItsTimeWithNoAnimation() {
        val empty = picture(null, { Toasts(ToastState()) }) { }
        val toasts = ToastState()
        Tv(null) { Toasts(toasts) }.use { tv ->
            toasts.show(TOAST)
            tv.wait(AnToast.STAY - 40)
            assertFalse(empty.sameAs(tv.picture()))
            tv.wait(80)
            assertTrue(empty.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun screensChangeAtNormalAndBackActsAtOnce() {
        val one = mutableStateListOf("A")
        val two = mutableStateListOf("A", "B")
        val first = picture(null, { Screens(one) }) { }
        val second = picture(null, { Screens(two) }) { }
        val stack = mutableStateListOf("A")
        Tv(Motion.Normal) { Screens(stack) }.use { tv ->
            stack += "B"
            tv.wait(AnNav.NORMAL_OPEN_IN_DELAY + AnNav.NORMAL_OPEN_IN / 2)
            assertBetween(first, second, tv.picture())
            tv.wait(AnNav.NORMAL_OPEN_IN)
            assertTrue(second.sameAs(tv.picture()))
            tv.press(KeyEvent.KEYCODE_BACK)
            assertEquals(listOf("A"), stack.toList())
            tv.wait(AnNav.NORMAL_BACK_IN_DELAY + AnNav.NORMAL_BACK_IN / 2)
            assertBetween(second, first, tv.picture())
            tv.wait(AnNav.NORMAL_BACK_IN)
            assertTrue(first.sameAs(tv.picture()))
            // Back while a screen opens.
            stack += "B"
            tv.wait(100)
            tv.press(KeyEvent.KEYCODE_BACK)
            assertEquals(listOf("A"), stack.toList())
            tv.wait(AnNav.NORMAL_BACK_IN_DELAY + AnNav.NORMAL_BACK_IN + 40)
            assertTrue(first.sameAs(tv.picture()))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun screensCrossfadeAtMinimal() {
        val two = mutableStateListOf("A", "B")
        val second = picture(null, { Screens(two) }) { }
        val stack = mutableStateListOf("A")
        Tv(Motion.Minimal) { Screens(stack) }.use { tv ->
            stack += "B"
            tv.wait(AnNav.MINIMAL / 2)
            assertFalse(second.sameAs(tv.picture()))
            tv.wait(AnNav.MINIMAL)
            assertTrue(second.sameAs(tv.picture()))
        }
    }

    private fun window(motion: Motion, inMillis: Int, outMillis: Int) {
        val closed = picture(null, { WithWindow() }) { }
        val opened = picture(null, { WithWindow() }) { open = true; wait(FRAME) }
        open = false
        Tv(motion) { WithWindow() }.use { tv ->
            open = true
            tv.wait(inMillis / 2)
            assertBetween(closed, opened, tv.picture())
            tv.wait(inMillis)
            assertTrue(opened.sameAs(tv.picture()))
            open = false
            tv.wait(outMillis / 2)
            assertBetween(opened, closed, tv.picture())
            tv.wait(outMillis)
            assertTrue(closed.sameAs(tv.picture()))
        }
    }

    /** Three "Continue watching" cards; the focus starts on the first. */
    @Composable
    private fun Cards() {
        var focused by remember { mutableIntStateOf(-1) }
        Row(Modifier.padding(start = 96.bp, top = 300.bp), horizontalArrangement = Arrangement.spacedBy(20.bp)) {
            repeat(3) { i ->
                ContinueCard(
                    "Card $i",
                    "S1 E$i",
                    PICTURE,
                    ImageKind.Episode,
                    0.5f,
                    { clicks++ },
                    Modifier.onFocusChanged {
                        if (it.isFocused) {
                            focused = i
                            focusedCard = i
                        }
                    }.then(if (i == 0) Modifier.focusedAtStart() else Modifier).then(if (i == 1) Modifier.focusRequester(secondCard) else Modifier),
                    pushed = focused in 0 until i,
                )
            }
        }
    }

    @Composable
    private fun Tabs() = TopBar(TimeFormat.Hours24, tabs = listOf("Films", "Séries", "Animés"), tabFocus = focusAtStart())

    @Composable
    private fun OneButton() = Button("Play", { clicks++ }, Modifier.focusedAtStart())

    /** A button under a window opened while [open] is true; Back closes it. */
    @Composable
    private fun WithWindow() {
        val button = remember { FocusRequester() }
        NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = open, onBackCompleted = { open = false })
        Button("Sign out", { open = true }, Modifier.focusRequester(button).padding(top = 400.bp, start = 96.bp))
        WindowHost(open) { ConfirmWindow("Sign out?", "Alex is removed from this TV.", "Sign out", { clicks++ }, { open = false }, width = 680) }
        LaunchedEffect(open) { if (!open) button.requestFocus() }
    }

    @Composable
    private fun Toasts(toasts: ToastState) = Box(Modifier.fillMaxSize()) { ToastHost(toasts) }

    @Composable
    private fun Screens(stack: MutableList<String>) {
        val motion = LocalMotion.current
        NavDisplay(
            backStack = stack,
            onBack = { stack.removeAt(stack.lastIndex) },
            transitionSpec = { screenChange(motion, back = false) },
            popTransitionSpec = { screenChange(motion, back = true) },
            predictivePopTransitionSpec = { screenChange(motion, back = true) },
            entryProvider = { key ->
                NavEntry(key) {
                    Box(Modifier.fillMaxSize().background(if (key == "A") Color(0xFF203040) else Color(0xFF402030))) {
                        BasicText(key, Modifier.padding(200.bp), style = Type.ErrorTitle)
                    }
                }
            },
        )
    }

    /** The picture of [content] at [motion] after [keys], once everything has settled. */
    private fun picture(motion: Motion?, content: @Composable () -> Unit, keys: Tv.() -> Unit): Bitmap =
        Tv(motion, content).use { tv ->
            tv.keys()
            tv.wait(1000)
            tv.picture()
        }

    /**
     * A board at [motion] (null: none provided, as in the other tests) with its own focus ring.
     * Keys and pictures go straight to the activity: ActivityScenario.onActivity waits for the main
     * looper to be idle (see [key]).
     */
    private class Tv(motion: Motion?, content: @Composable () -> Unit) : AutoCloseable {
        private val scenario = ActivityScenario.launch(ComponentActivity::class.java)
        private lateinit var activity: ComponentActivity

        init {
            scenario.onActivity {
                activity = it
                it.setContent {
                    Board {
                        when (motion) {
                            Motion.Normal -> ProvideMotion(Animations.Normal) { FocusRingArea(content) }
                            Motion.Minimal -> ProvideMotion(Animations.Minimal) { FocusRingArea(content) }
                            else -> FocusRingArea(content)
                        }
                    }
                }
            }
            idle(1000)
            // From here a frame comes each 16 ms of the test clock. Unpaused, Robolectric moves its
            // clock each time a frame is asked for, and an animation plays in one go.
            ShadowChoreographer.setPaused(true)
            ShadowChoreographer.setFrameDelay(Duration.ofMillis(FRAME.toLong()))
            wait(FRAME)
        }

        fun press(code: Int) {
            key(KeyEvent.ACTION_DOWN, code)
            key(KeyEvent.ACTION_UP, code)
        }

        /** Sends a key. What it changes at once (focus, back stack, clicks) is done on return; the rest waits for [wait]. */
        fun key(action: Int, code: Int, repeat: Int = 0) {
            activity.window.decorView.dispatchKeyEvent(KeyEvent(0, 0, action, code, repeat))
        }

        /**
         * Moves the test clock by [millis], one frame at a time (paused, Robolectric gives one frame
         * per move), and draws each frame as the TV does: Robolectric lays a Compose screen out
         * again only when something draws it.
         */
        fun wait(millis: Int) {
            var left = millis
            while (left > 0) {
                val step = minOf(left, FRAME)
                idle(step)
                picture()
                left -= step
            }
        }

        fun picture(): Bitmap {
            val view = activity.window.decorView
            return Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }

        override fun close() {
            // Unpaused, with the frame already asked for, so that the next activity can start.
            ShadowChoreographer.setPaused(false)
            idle(FRAME)
            scenario.close()
        }
    }

    /** [now] is neither [start] nor [end]: the animation is on its way. */
    private fun assertBetween(start: Bitmap, end: Bitmap, now: Bitmap) {
        assertFalse("Not at the start any more", start.sameAs(now))
        assertFalse("Not at the end yet", end.sameAs(now))
    }

    private companion object {
        const val FRAME = 16
        val TOAST = ToastData("Can't mark as watched", "The server did not answer. Try again.")

        fun idle(millis: Int) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis.toLong()))
    }
}
