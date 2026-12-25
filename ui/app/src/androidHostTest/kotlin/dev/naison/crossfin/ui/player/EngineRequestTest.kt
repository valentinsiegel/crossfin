package dev.naison.crossfin.ui.player

import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.ui.TEST_TIMEOUT
import java.net.InetSocketAddress
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the engine's player asks a server for a plan: no token in a URL, the header each time. */
@RunWith(RobolectricTestRunner::class)
class EngineRequestTest {
    private val header = "MediaBrowser Token=\"t\""

    /** Each request: its path and query, and its Authorization header. */
    private val asked = LinkedBlockingQueue<Pair<String, String?>>()
    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { exchange ->
                asked +=
                    exchange.requestURI.toString() to
                        exchange.requestHeaders.getFirst("Authorization")
                val playlist =
                    "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1000\nmain.m3u8?DeviceId=d\n"
                        .toByteArray()
                        .takeIf { exchange.requestURI.path.endsWith("/master.m3u8") }
                if (playlist != null) exchange.sendResponseHeaders(200, playlist.size.toLong())
                else exchange.sendResponseHeaders(404, -1)
                exchange.responseBody.use { if (playlist != null) it.write(playlist) }
            }
            start()
        }
    private val address = "http://127.0.0.1:${server.address.port}"
    private val engine = testEngine()

    @After
    fun stop() {
        engine.release()
        server.stop(0)
    }

    private fun next() = asked.poll(TEST_TIMEOUT, TimeUnit.MILLISECONDS)

    @Test(timeout = TEST_TIMEOUT)
    fun aFileIsAskedWithThePlansAuthorizationHeader() {
        val file = "/Videos/1/stream.mkv?static=true"
        engine.open(
            plan("p1").copy(url = address + file, authorization = Secret(header)),
            Duration.ZERO,
            play = false,
        )
        assertEquals(file to header, next())
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aPlaylistAndWhatItListsAreAskedWithTheHeader() {
        val playlist = "/videos/1/master.m3u8?DeviceId=d"
        engine.open(
            plan("p1", transcoded = true)
                .copy(url = address + playlist, authorization = Secret(header)),
            Duration.ZERO,
            play = false,
        )
        assertEquals(playlist to header, next())
        assertEquals("/videos/1/main.m3u8?DeviceId=d" to header, next())
    }
}
