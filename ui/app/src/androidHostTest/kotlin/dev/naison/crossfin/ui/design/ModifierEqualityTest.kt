package dev.naison.crossfin.ui.design

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.ui.TEST_TIMEOUT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A modifier of the design package is equal to the one made by the composition before with the same
 * arguments: Compose then leaves its nodes alone, and does not measure or draw the element again.
 */
@RunWith(RobolectricTestRunner::class)
class ModifierEqualityTest {
    @Before fun setUp() = registerActivity()

    @Test(timeout = TEST_TIMEOUT)
    fun aFocusableElementIsEqualFromOneCompositionToTheNext() = assertEqualWhenComposedAgain {
        var focused by remember { mutableStateOf(false) }
        Modifier.focusClick(
            CLICK,
            { focused = it },
            onLongClick = CLICK,
            enlarge = 1.08f,
            enlargeFrom = TransformOrigin(0f, 0.5f),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aStackedElementIsEqualFromOneCompositionToTheNext() {
        val stacking = Stacking()
        assertEqualWhenComposedAgain { Modifier.stacked(stacking) }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aWidenedElementIsEqualFromOneCompositionToTheNext() {
        assertEqualWhenComposedAgain { Modifier.widenWhenFocused(true, 1.08f) }
        assertNotEquals(
            Modifier.widenWhenFocused(true, 1.08f),
            Modifier.widenWhenFocused(false, 1.08f),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aSlidingPageIsEqualFromOneCompositionToTheNext() = assertEqualWhenComposedAgain {
        val slide = rememberSlide()
        Modifier.slidingPage(slide).slideTo(slide, unbounded = true) { 4f }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aFadedStripIsEqualFromOneCompositionToTheNext() = assertEqualWhenComposedAgain {
        Modifier.edgeFade(rememberScrollState(), 22.bp)
    }

    /** Composes [modifier] twice and compares what it gave. */
    private fun assertEqualWhenComposedAgain(modifier: @Composable () -> Modifier) {
        val made = mutableListOf<Modifier>()
        var pass by mutableIntStateOf(0)
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    // Reading `pass` makes this content compose again when it changes.
                    if (pass >= 0) made += modifier()
                }
            }
            idle(100)
            pass++
            idle(100)
        }
        assertEquals("compositions", 2, made.size)
        assertEquals(made[0], made[1])
    }

    private companion object {
        val CLICK = {}
    }
}
