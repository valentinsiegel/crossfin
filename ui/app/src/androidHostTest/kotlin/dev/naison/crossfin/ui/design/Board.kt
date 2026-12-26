package dev.naison.crossfin.ui.design

import android.content.pm.ActivityInfo
import android.graphics.drawable.ColorDrawable
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.test.core.app.ActivityScenario
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.Duration
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** Stands for a server picture in screenshots: Coil returns this colour for any request. */
const val IMAGE = "picture"

/**
 * Renders [content] on a [Board], lets it settle for a second (focus scrolling, first frames), then
 * records the screenshot under the test's name.
 */
fun captureBoard(content: @Composable BoxScope.() -> Unit) {
    registerActivity()
    ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
        scenario.onActivity { it.setContent { Board(content) } }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        scenario.onActivity { it.window.decorView.captureRoboImage() }
    }
}

/**
 * [captureBoard] on a tablet: [content] is drawn as on a phone or a tablet ([ProvideTouch]). The
 * test class or method sets the size with TABLET_LANDSCAPE or TABLET_PORTRAIT. [before]: what the
 * finger does first.
 */
fun captureTouchBoard(
    before: ActivityScenario<ComponentActivity>.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit,
) {
    registerActivity()
    ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
        scenario.onActivity { it.setContent { ProvideTouch(true) { Board(content) } } }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        scenario.before()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        scenario.onActivity { it.window.decorView.captureRoboImage() }
    }
}

/** One touch event at ([x], [y]) dp of a tablet; returns the time of its down event. */
fun ActivityScenario<ComponentActivity>.touch(
    action: Int,
    x: Int,
    y: Int,
    down: Long = SystemClock.uptimeMillis(),
): Long {
    onActivity {
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x * 2f, y * 2f, 0)
        it.window.decorView.dispatchTouchEvent(event)
        event.recycle()
    }
    shadowOf(Looper.getMainLooper()).idle()
    return down
}

fun ActivityScenario<ComponentActivity>.tap(x: Int, y: Int) {
    val down = touch(MotionEvent.ACTION_DOWN, x, y)
    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
    touch(MotionEvent.ACTION_UP, x, y, down)
}

/**
 * Records the screen as the screenshot [name], for a class whose French subclass needs files of its
 * own: [name] starts with the name of the running class.
 */
fun ActivityScenario<ComponentActivity>.capture(name: String) = onActivity {
    it.window.decorView.captureRoboImage("build/outputs/roborazzi/$name.png")
}

/** Declares the test activity, full screen with no title bar. */
fun registerActivity() {
    val app = RuntimeEnvironment.getApplication()
    shadowOf(app.packageManager)
        .addOrUpdateActivity(
            ActivityInfo().apply {
                name = ComponentActivity::class.java.name
                packageName = app.packageName
                theme = android.R.style.Theme_Material_NoActionBar_Fullscreen
            },
        )
}

/** A 1920×1080 black board. Pictures load at once as a flat colour. */
@OptIn(ExperimentalCoilApi::class)
@Composable
fun Board(content: @Composable BoxScope.() -> Unit) {
    CompositionLocalProvider(
        LocalInspectionMode provides true,
        LocalAsyncImagePreviewHandler provides
            AsyncImagePreviewHandler { ColorDrawable(0xFF34404C.toInt()).asImage() },
        LocalClockMinute provides 21 * 60 + 47,
    ) {
        ProvideTextStyles { Box(Modifier.fillMaxSize().background(Color.Black), content = content) }
    }
}

/**
 * Gives this element (or its first focusable child) the focus when the board opens, then moves the
 * focus [moves] times in [direction].
 */
@Composable
fun Modifier.focusedAtStart(
    moves: Int = 0,
    direction: FocusDirection = FocusDirection.Right,
): Modifier {
    val requester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) {
        withFrameNanos {}
        requester.requestFocus()
        repeat(moves) {
            repeat(10) { withFrameNanos {} } // frames follow the test clock; delay() would not
            focusManager.moveFocus(direction)
        }
    }
    return focusRequester(requester)
}

/** A focus requester that takes the focus when the board opens. */
@Composable
fun focusAtStart(): FocusRequester {
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // After the first layout, so that a scrolling parent can bring it into view.
        withFrameNanos {}
        requester.requestFocus()
    }
    return requester
}
