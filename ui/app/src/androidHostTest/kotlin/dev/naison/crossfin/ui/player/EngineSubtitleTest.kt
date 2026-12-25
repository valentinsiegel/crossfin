package dev.naison.crossfin.ui.player

import android.os.Looper
import dev.naison.crossfin.core.Conversion
import dev.naison.crossfin.core.SubtitleDelivery
import kotlin.time.Duration
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * The engine's separate subtitle files: the plan kept until the file's tracks are known, and a
 * download that stops.
 */
@RunWith(RobolectricTestRunner::class)
class EngineSubtitleTest {
    private val reads = mutableListOf<String>()

    /** A file that never comes, as the server reading a track out of a whole film. */
    private val engine = testEngine {
        reads += "asked"
        try {
            awaitCancellation()
        } finally {
            reads += "cancelled"
        }
    }
    private val inFile =
        plan("p1", subtitleIndex = 3)
            .copy(
                subtitleTracks = listOf(subtitle(3, SubtitleDelivery.Embedded, fileUrl = "file3")),
            )

    @Test
    fun aSubtitleChosenBeforeTheTracksAreKnownIsTheOneSelectedOnceTheyAre() {
        engine.open(inFile, Duration.ZERO, play = false)
        assertSame(inFile, engine.pending)
        val switched =
            inFile.copy(
                subtitleTracks = listOf(subtitle(3, SubtitleDelivery.External).copy(url = "file3")),
            )
        engine.selectSubtitle(switched, 3)
        assertSame("a delay set while a new plan opens", switched, engine.pending)
        engine.selectSubtitle(inFile.copy(subtitleIndex = null), null)
        assertNull("Off", engine.pending?.subtitleIndex)
        engine.release()
    }

    @Test
    fun anotherSubtitleCancelsTheFileAskedBefore() {
        val events = mutableListOf<String>()
        engine.listener =
            object : PlayerEngine.Listener {
                override fun onState(state: EngineState) = Unit

                override fun onPlaying(playing: Boolean) = Unit

                override fun onError(convert: Conversion?) = Unit

                override fun onSubtitleFailed() {
                    events += "failed"
                }

                override fun onSubtitleLoaded() {
                    events += "loaded"
                }
            }
        val file =
            inFile.copy(
                subtitleTracks = listOf(subtitle(3, SubtitleDelivery.External).copy(url = "file3")),
            )
        engine.selectSubtitle(file, 3)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf("asked"), reads)
        engine.selectSubtitle(inFile.copy(subtitleIndex = null), null)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf("asked", "cancelled"), reads)
        assertEquals("a cancelled file tells nothing", emptyList<String>(), events)
        engine.release()
    }
}
