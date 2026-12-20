package dev.naison.crossfin.ui.design

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.core.Animations
import org.junit.Assert.assertFalse
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration

/* The scene of an animation test: a board at a level, on the test clock (no real time passes). */

/** One frame of the test clock, in ms. */
internal const val FRAME = 16

internal fun idle(millis: Int) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis.toLong()))

/** The picture of [content] at [motion] after [keys], once everything has settled. */
internal fun picture(motion: Motion?, content: @Composable () -> Unit, keys: Tv.() -> Unit): Bitmap =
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
internal class Tv(motion: Motion?, content: @Composable () -> Unit) : AutoCloseable {
    private val scenario = ActivityScenario.launch(ComponentActivity::class.java)
    private lateinit var activity: ComponentActivity

    init {
        // Content that loops (loading band, spinner) must start after this: unpaused, the clock
        // does not move from frame to frame and the loop never lets this idle end.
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
internal fun assertBetween(start: Bitmap, end: Bitmap, now: Bitmap) {
    assertFalse("Not at the start any more", start.sameAs(now))
    assertFalse("Not at the end yet", end.sameAs(now))
}
