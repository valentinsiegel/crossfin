package dev.naison.crossfin.ui.design

import android.graphics.drawable.ColorDrawable
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ActivityScenario
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.compose.AsyncImagePreviewHandler
import coil3.compose.LocalAsyncImagePreviewHandler
import dev.naison.crossfin.core.ClockSetting
import dev.naison.crossfin.core.DisplaySettings
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Settings › Display › On screen on the top bar clock, the cards' badges and the detail backdrop; a
 * change shows at once.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class DisplayTest {
    private val display = mutableStateOf(DisplaySettings(timeFormat = TimeFormat.Hours24))

    /** The pictures asked, by their model. */
    private val pictures = mutableListOf<String>()

    @Test(timeout = TEST_TIMEOUT)
    fun topBarClockFollowsClockAndTimeFormat() =
        screen({ TopBar(onSearch = {}, onSettings = {}) }) { texts ->
            assertTrue("21:47" in texts())
            display.value = display.value.copy(timeFormat = TimeFormat.Hours12)
            assertTrue("9:47 PM" in texts())
            display.value = display.value.copy(clock = ClockSetting.Always)
            assertTrue("9:47 PM" in texts())
            display.value = display.value.copy(clock = ClockSetting.DuringPlayback)
            assertFalse(texts().any { "9:47" in it })
            display.value = display.value.copy(clock = ClockSetting.Never)
            assertFalse(texts().any { "9:47" in it })
        }

    @Test(timeout = TEST_TIMEOUT)
    fun topBarClockFollowsTheTimeFormatOfTheTv() {
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        fun set(value: String) {
            Settings.System.putString(resolver, Settings.System.TIME_12_24, value)
            resolver.notifyChange(Settings.System.getUriFor(Settings.System.TIME_12_24), null)
        }
        set("24")
        display.value = display.value.copy(timeFormat = TimeFormat.System)
        screen({ TopBar(onSearch = {}, onSettings = {}) }) { texts ->
            assertTrue("21:47" in texts())
            set("12")
            assertTrue("9:47 PM" in texts())
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun badgesFollowTheirSettings() =
        screen({
            Row {
                PosterCard("Film", null, ImageKind.Film, {}, watched = true)
                PosterCard("Show", null, ImageKind.Show, {}, remaining = 3)
                EpisodeCard("Episode", null, null, {}, watched = true)
            }
        }) { texts ->
            assertEquals(2, texts().count { it == "Watched" })
            assertTrue("3 episodes left" in texts())
            display.value = display.value.copy(watchedBadges = false)
            assertFalse("Watched" in texts())
            assertTrue("3 episodes left" in texts())
            display.value = display.value.copy(watchedBadges = true, episodeCountBadge = false)
            assertEquals(2, texts().count { it == "Watched" })
            assertFalse("3 episodes left" in texts())
        }

    @Test(timeout = TEST_TIMEOUT)
    fun backgroundImagesOffLoadsNoBackdrop() {
        display.value = display.value.copy(backgroundImages = false)
        screen({ Box(Modifier.fillMaxSize()) { Backdrop("backdrop") } }) { frames ->
            val _ = frames()
            assertTrue(pictures.isEmpty())
            display.value = display.value.copy(backgroundImages = true)
            val _ = frames()
            assertEquals(setOf("backdrop"), pictures.toSet())
        }
    }

    /**
     * Shows [content] with [display]; [check] gets the texts and content descriptions on screen,
     * read after the frames.
     */
    @OptIn(ExperimentalCoilApi::class)
    private fun screen(
        content: @Composable () -> Unit,
        check: (texts: () -> List<String>) -> Unit,
    ) {
        registerActivity()
        val preview = AsyncImagePreviewHandler { request ->
            pictures += request.data.toString()
            ColorDrawable(0xFF34404C.toInt()).asImage()
        }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        CompositionLocalProvider(
                            LocalDisplay provides display.value,
                            LocalAsyncImagePreviewHandler provides preview,
                        ) {
                            content()
                        }
                    }
                }
            }
            check {
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
                val texts = mutableListOf<String>()
                scenario.onActivity { activity ->
                    fun roots(view: View): List<ViewRootForTest> =
                        when {
                            view is ViewRootForTest -> listOf(view)
                            view is ViewGroup ->
                                (0 until view.childCount).flatMap { roots(view.getChildAt(it)) }
                            else -> emptyList()
                        }
                    fun collect(node: SemanticsNode) {
                        node.config.getOrNull(SemanticsProperties.Text)?.forEach {
                            texts += it.text
                        }
                        node.config.getOrNull(SemanticsProperties.ContentDescription)?.let {
                            texts += it
                        }
                        node.children.forEach(::collect)
                    }
                    roots(activity.window.decorView).forEach {
                        collect(it.semanticsOwner.unmergedRootSemanticsNode)
                    }
                }
                texts
            }
        }
    }
}
