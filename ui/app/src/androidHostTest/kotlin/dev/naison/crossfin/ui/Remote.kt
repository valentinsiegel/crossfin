package dev.naison.crossfin.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.toSize
import androidx.test.core.app.ActivityScenario
import java.time.Duration
import org.robolectric.Shadows.shadowOf

/** Sends key presses to the activity, as the remote does. */
class Remote(private val scenario: ActivityScenario<ComponentActivity>) {
    fun press(code: Int, times: Int = 1) =
        repeat(times) {
            send(KeyEvent(KeyEvent.ACTION_DOWN, code))
            send(KeyEvent(KeyEvent.ACTION_UP, code))
        }

    /**
     * A held key: one press then [repeats] automatic repeats, as the remote sends them, then the
     * release.
     */
    fun hold(code: Int, repeats: Int) {
        val down = SystemClock.uptimeMillis()
        for (i in 0..repeats) send(
            KeyEvent(down, SystemClock.uptimeMillis(), KeyEvent.ACTION_DOWN, code, i),
            Duration.ofMillis(50),
        )
        send(KeyEvent(down, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, code, 0))
    }

    /**
     * "Hold OK": long enough for the long press, whose timer runs on the real clock, then the
     * repeats and the release.
     */
    fun holdOk() {
        send(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 0))
        Thread.sleep(700)
        idle()
        (1..5).forEach {
            send(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, it))
        }
        send(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER))
        draw()
    }

    /**
     * Draws the window once. Robolectric does not lay out a Compose screen again after a state
     * change until something draws it; on a TV the next frame does.
     */
    fun draw() {
        scenario.onActivity {
            val view = it.window.decorView
            view.draw(Canvas(Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)))
        }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
    }

    /**
     * Where the element that has the focus is laid out in the window, in px, with the layers' moves
     * and scales but before any clip. Null when nothing has the focus.
     */
    fun focusedBounds(): Rect? {
        var bounds: Rect? = null
        scenario.onActivity { activity ->
            fun roots(view: View): List<ViewRootForTest> =
                when {
                    view is ViewRootForTest -> listOf(view)
                    view is ViewGroup ->
                        (0 until view.childCount).flatMap { roots(view.getChildAt(it)) }
                    else -> emptyList()
                }
            fun focused(node: SemanticsNode): SemanticsNode? =
                if (node.config.getOrNull(SemanticsProperties.Focused) == true) node
                else node.children.firstNotNullOfOrNull { focused(it) }
            val node =
                roots(activity.window.decorView).firstNotNullOfOrNull {
                    focused(it.semanticsOwner.unmergedRootSemanticsNode)
                }
            bounds = node?.let { Rect(it.positionInRoot, it.size.toSize()) }
        }
        return bounds
    }

    private fun send(event: KeyEvent, wait: Duration = Duration.ofSeconds(1)) {
        scenario.onActivity { it.window.decorView.dispatchKeyEvent(event) }
        shadowOf(Looper.getMainLooper()).idleFor(wait)
    }
}

/**
 * Where the card whose first text is [title] is laid out in the window, in px, as
 * [Remote.focusedBounds].
 */
fun ComponentActivity.cardBounds(title: String): Rect? {
    fun roots(view: View): List<ViewRootForTest> =
        when {
            view is ViewRootForTest -> listOf(view)
            view is ViewGroup -> (0 until view.childCount).flatMap { roots(view.getChildAt(it)) }
            else -> emptyList()
        }
    fun find(node: SemanticsNode): SemanticsNode? =
        if (node.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text == title) node
        else node.children.firstNotNullOfOrNull { find(it) }
    val node =
        roots(window.decorView).firstNotNullOfOrNull { find(it.semanticsOwner.rootSemanticsNode) }
    return node?.let { Rect(it.positionInRoot, it.size.toSize()) }
}

/** The back stack of the app that [activity] shows. */
fun backStackOf(activity: ComponentActivity): SnapshotStateList<Screen> {
    val store = activity.viewModelStore
    return store.keys().firstNotNullOf { store[it] as? BackStack }.screens
}

/** Runs what the main thread has to do, for one second of the test clock. */
fun idle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))

/** A focus or scroll regression fails the test instead of keeping a Gradle daemon busy. */
const val TEST_TIMEOUT = 60_000L

/** For a test that starts the screen many times, once for each case it checks. */
const val LONG_TEST_TIMEOUT = 300_000L

/** The item and start of each player opened, without what the opener showed while it loads. */
fun List<Screen>.starts() = map {
    (it as Screen.Player).let { player -> player.itemId to player.start }
}
