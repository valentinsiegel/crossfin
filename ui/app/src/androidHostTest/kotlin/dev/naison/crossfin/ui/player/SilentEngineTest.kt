package dev.naison.crossfin.ui.player

import androidx.media3.common.C
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration

/** The test switch of debug builds ([silentPlayback]): a silent engine plays no audio track, a normal one always can. */
@RunWith(RobolectricTestRunner::class)
class SilentEngineTest {
    private fun audioDisabled(silent: Boolean): List<Boolean> {
        val engine = ExoPlayerEngine(ApplicationProvider.getApplicationContext(), silent)
        fun disabled() = C.TRACK_TYPE_AUDIO in engine.player.trackSelectionParameters.disabledTrackTypes
        val states = mutableListOf(disabled())
        engine.open(plan("s1"), Duration.ZERO, play = false)
        states += disabled()
        engine.open(plan("s2", transcoded = true, audioIndex = 2), Duration.ZERO, play = false)
        states += disabled()
        engine.release()
        return states
    }

    @Test
    fun aSilentEngineDisablesAudioFromTheStartAndKeepsItDisabled() {
        assertEquals(listOf(true, true, true), audioDisabled(silent = true))
    }

    @Test
    fun aNormalEngineNeverDisablesAudio() {
        assertEquals(listOf(false, false, false), audioDisabled(silent = false))
    }
}
