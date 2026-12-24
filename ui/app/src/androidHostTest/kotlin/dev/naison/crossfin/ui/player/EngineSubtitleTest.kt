package dev.naison.crossfin.ui.player

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import dev.naison.crossfin.core.Conversion
import dev.naison.crossfin.core.SubtitleDelivery
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.time.Duration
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
    private val engine = ExoPlayerEngine(ApplicationProvider.getApplicationContext())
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
    fun anotherSubtitleClosesTheDownloadOfTheFileBefore() {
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
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            server.soTimeout = 5_000
            // A server that never answers, as the server reading a track out of a whole film.
            val url = "http://127.0.0.1:${server.localPort}/Subtitles/3/0/Stream.srt"
            val file =
                inFile.copy(
                    subtitleTracks =
                        listOf(
                            subtitle(3, SubtitleDelivery.External).copy(url = url, fileUrl = url),
                        ),
                )
            engine.selectSubtitle(file, 3)
            shadowOf(Looper.getMainLooper()).idle()
            server.accept().use { socket ->
                socket.soTimeout = 5_000
                engine.selectSubtitle(inFile.copy(subtitleIndex = null), null)
                shadowOf(Looper.getMainLooper()).idle()
                // The request, then the end of the stream once the engine closed the connection; a
                // read timeout fails the test.
                val input = socket.getInputStream()
                while (input.read() != -1) Unit
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("a cancelled file tells nothing", emptyList<String>(), events)
        engine.release()
    }
}
