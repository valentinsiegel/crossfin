package dev.naison.crossfin.ui.design

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.core.Animations
import java.time.Duration
import org.junit.Assert.assertFalse
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowTrace

/* The scene of an animation test: a board at a level, on the test clock (no real time passes). */

/** One frame of the test clock, in ms. */
internal const val FRAME = 16

/*
 * Robolectric keeps the pixels of a bitmap outside the Java heap, where the garbage collector does
 * not count them: the pictures a test takes are freed when it ends ([releasePictures], in @After).
 */
private val pictures = mutableListOf<Bitmap>()

private fun Bitmap.kept(): Bitmap = also { pictures += it }

internal fun releasePictures() {
    pictures.forEach(Bitmap::recycle)
    pictures.clear()
}

/** The part [r] of this picture, in screen px: x, y, width, height. */
internal fun Bitmap.crop(r: IntArray): Bitmap =
    Bitmap.createBitmap(this, r[0], r[1], r[2], r[3]).kept()

internal fun idle(millis: Int) =
    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis.toLong()))

/** The picture of [content] at [motion] after [keys], once everything has settled. */
internal fun picture(
    motion: Motion?,
    content: @Composable () -> Unit,
    keys: Tv.() -> Unit,
): Bitmap =
    Tv(motion, content).use { tv ->
        tv.keys()
        tv.wait(1000)
        tv.picture()
    }

/**
 * A board at [motion] (null: none provided, as in the other tests) with its own focus ring. Keys
 * and pictures go straight to the activity: ActivityScenario.onActivity waits for the main looper
 * to be idle (see [key]).
 */
internal class Tv(motion: Motion?, content: @Composable () -> Unit) : AutoCloseable {
    private val scenario = ActivityScenario.launch(ComponentActivity::class.java)
    private lateinit var activity: ComponentActivity

    /**
     * What [wait] draws each frame on: one pixel. Drawing lays the screen out; filling 1920×1080
     * pixels at each frame took most of the time of these tests, for pictures nobody looked at.
     */
    private val frame = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    private val frameCanvas = Canvas(frame)

    init {
        // Content that loops (loading band, spinner) must start after this: unpaused, the clock
        // does not move from frame to frame and the loop never lets this idle end.
        scenario.onActivity {
            activity = it
            it.setContent {
                Board {
                    when (motion) {
                        Motion.Normal -> ProvideMotion(Animations.Normal) { FocusRingArea(content) }
                        Motion.Minimal ->
                            ProvideMotion(Animations.Minimal) { FocusRingArea(content) }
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

    /**
     * Sends a key. What it changes at once (focus, back stack, clicks) is done on return; the rest
     * waits for [wait].
     */
    fun key(action: Int, code: Int, repeat: Int = 0) {
        activity.window.decorView.dispatchKeyEvent(KeyEvent(0, 0, action, code, repeat))
    }

    /**
     * The keyboard's action key ([EditorInfo.IME_ACTION_DONE], ...) on the view that has the focus.
     */
    fun imeAction(action: Int) {
        activity.window.decorView
            .findFocus()
            .onCreateInputConnection(EditorInfo())!!
            .performEditorAction(action)
    }

    /**
     * Moves the test clock by [millis], one frame at a time (paused, Robolectric gives one frame
     * per move), and draws each frame as the TV does: Robolectric lays a Compose screen out again
     * only when something draws it. The picture of a frame is taken only by [picture].
     */
    fun wait(millis: Int) {
        var left = millis
        while (left > 0) {
            val step = minOf(left, FRAME)
            idle(step)
            activity.window.decorView.draw(frameCanvas)
            // Robolectric keeps every trace section until the test ends, and each frame adds some.
            ShadowTrace.getPreviousSections().clear()
            left -= step
        }
    }

    fun picture(): Bitmap {
        val view = activity.window.decorView
        return Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            .also { view.draw(Canvas(it)) }
            .kept()
    }

    /** The part [r] of the screen, in screen px: x, y, width, height. Not kept: recycle it. */
    fun picture(r: IntArray): Bitmap =
        Bitmap.createBitmap(r[2], r[3], Bitmap.Config.ARGB_8888).also {
            val canvas = Canvas(it)
            canvas.translate(-r[0].toFloat(), -r[1].toFloat())
            activity.window.decorView.draw(canvas)
        }

    /** [block] on the activity, from the test thread. */
    fun <T> withActivity(block: (ComponentActivity) -> T): T = block(activity)

    override fun close() {
        // A loop still running (spinner, loading band) keeps the unpaused idle below from ending
        // for minutes.
        activity.setContent {}
        wait(2 * FRAME)
        frame.recycle()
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
