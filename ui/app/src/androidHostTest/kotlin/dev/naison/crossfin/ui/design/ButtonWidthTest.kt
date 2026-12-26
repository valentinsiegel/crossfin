package dev.naison.crossfin.ui.design

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = TV_1080P)
class ButtonWidthTest {
    /** AnWatchedNorm: the button keeps its width when its words change. */
    @Test(timeout = TEST_TIMEOUT)
    fun aButtonWithTwoTextsHasOneWidth() {
        var watched by mutableStateOf(false)
        val widths = mutableListOf<Int>()
        registerActivity()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        Button(
                            if (watched) "Watched" else "Mark as watched",
                            {},
                            Modifier.onSizeChanged { size -> widths += size.width },
                            otherText = if (watched) "Mark as watched" else "Watched",
                        )
                    }
                }
            }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            watched = true
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        }
        assertTrue(widths.first() > 0)
        assertEquals("one size", 1, widths.size)
    }
}
