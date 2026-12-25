package dev.naison.crossfin.data.jellyfin

import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.SubtitleTrack
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.jellyfin.sdk.model.api.MediaProtocol
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaSourceType
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PlaybackInfoResponse
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod

/**
 * The separate file of a text track inside the video
 * ([dev.naison.crossfin.core.SubtitleTrack.fileUrl]), from a fake server.
 */
class SubtitleFileTest {
    init {
        useAndroidLog()
    }

    private val itemId = "00000000000000000000000000000002"

    private fun stream(
        index: Int,
        codec: String,
        method: SubtitleDeliveryMethod,
        external: Boolean,
        text: Boolean,
    ) =
        MediaStream(
            type = MediaStreamType.SUBTITLE,
            index = index,
            codec = codec,
            deliveryMethod = method,
            deliveryUrl =
                if (method == SubtitleDeliveryMethod.EXTERNAL)
                    "/Videos/$itemId/source/Subtitles/$index/0/Stream.srt?ApiKey=t"
                else null,
            isInterlaced = false,
            isDefault = false,
            isForced = false,
            isHearingImpaired = false,
            isOriginal = false,
            isExternal = external,
            isTextSubtitleStream = text,
            supportsExternalStream = text,
        )

    private val answer =
        PlaybackInfoResponse(
            mediaSources =
                listOf(
                    MediaSourceInfo(
                        protocol = MediaProtocol.FILE,
                        type = MediaSourceType.DEFAULT,
                        id = "source",
                        container = "mkv",
                        isRemote = false,
                        readAtNativeFramerate = false,
                        ignoreDts = false,
                        ignoreIndex = false,
                        genPtsInput = false,
                        supportsTranscoding = true,
                        supportsDirectStream = true,
                        supportsDirectPlay = true,
                        isInfiniteStream = false,
                        requiresOpening = false,
                        requiresClosing = false,
                        requiresLooping = false,
                        supportsProbing = true,
                        transcodingSubProtocol = MediaStreamProtocol.HTTP,
                        hasSegments = false,
                        mediaStreams =
                            listOf(
                                stream(
                                    3,
                                    "subrip",
                                    SubtitleDeliveryMethod.EMBED,
                                    external = false,
                                    text = true,
                                ),
                                stream(
                                    4,
                                    "pgssub",
                                    SubtitleDeliveryMethod.EMBED,
                                    external = false,
                                    text = false,
                                ),
                                stream(
                                    5,
                                    "subrip",
                                    SubtitleDeliveryMethod.EXTERNAL,
                                    external = true,
                                    text = true,
                                ),
                            ),
                    ),
                ),
            playSessionId = "p1",
        )

    /** The Authorization header of each request, by path. */
    private val authorizations = ConcurrentHashMap<String, String>()

    private val server = fakeServer()

    private fun fakeServer() =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = Executors.newCachedThreadPool()
            createContext("/") { exchange ->
                val path = exchange.requestURI.path
                authorizations[path] = exchange.requestHeaders.getFirst("Authorization").orEmpty()
                val bytes =
                    when {
                        path.endsWith("/PlaybackInfo") ->
                            Json.encodeToString(PlaybackInfoResponse.serializer(), answer)
                                .toByteArray()
                        path.endsWith("/Stream.srt") -> "1".toByteArray()
                        else -> null
                    }
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(
                    if (bytes != null) 200 else 500,
                    (bytes?.size ?: 0).toLong(),
                )
                exchange.responseBody.use { it.write(bytes ?: ByteArray(0)) }
            }
            start()
        }

    private val address = "http://127.0.0.1:${server.address.port}"

    private val data = signedInData(address)

    @AfterTest
    fun stop() {
        runBlocking { data.connection.signOut() }
        server.stop(0)
    }

    private val capabilities =
        PlayerCapabilities(
            setOf("mkv"),
            setOf("h264"),
            setOf("aac"),
            emptySet(),
            1920,
            1080,
            6,
            20_000_000,
            setOf("srt"),
            setOf("srt"),
        )

    @Test
    fun onlyATextTrackInsideTheFileHasAFileAndOnlyAPictureTrackIsAPicture() {
        val plan =
            (runBlocking { data.playback.prepare(itemId, Duration.ZERO, null, 3, capabilities) }
                    as Outcome.Success)
                .value
        val (inside, picture, external) = plan.subtitleTracks
        assertEquals(SubtitleDelivery.Embedded, inside.delivery)
        val url = requireNotNull(inside.fileUrl)
        assertTrue(
            url.startsWith("$address/Videos/") && "/source/Subtitles/3/Stream.srt?" in url,
            url,
        )
        assertFalse("ApiKey" in url, url)
        assertEquals(
            "$address/Videos/$itemId/source/Subtitles/5/0/Stream.srt",
            external.url,
            "the token the server wrote is taken out",
        )
        assertFalse("ApiKey" in plan.url, plan.url)
        assertTrue("Token=\"t\"" in plan.authorization.reveal())
        assertFalse(inside.picture)
        assertNull(picture.fileUrl)
        assertTrue(picture.picture)
        assertNull(external.fileUrl, "a file already")
        assertFalse(external.picture)
    }

    private fun track(url: String) =
        SubtitleTrack(
            3,
            null,
            null,
            "srt",
            false,
            false,
            false,
            SubtitleDelivery.External,
            url,
            "srt",
            null,
        )

    @Test
    fun aSubtitleFileIsReadAndAMissingOneIsAFailure() = runBlocking {
        val file = data.playback.subtitleFile(track("$address/Subtitles/3/Stream.srt"))
        assertEquals("1", (file as Outcome.Success).value.decodeToString())
        assertTrue(data.playback.subtitleFile(track("$address/missing")) is Outcome.Failure)
    }

    @Test
    fun theTokenGoesInTheHeaderAndOnlyToTheServer() = runBlocking {
        data.playback.subtitleFile(track("$address/Subtitles/3/Stream.srt"))
        assertTrue("Token=\"t\"" in authorizations.getValue("/Subtitles/3/Stream.srt"))
        val other = fakeServer()
        try {
            val elsewhere = "http://127.0.0.1:${other.address.port}/other/Stream.srt"
            assertTrue(data.playback.subtitleFile(track(elsewhere)) is Outcome.Success)
            assertEquals("", authorizations.getValue("/other/Stream.srt"))
        } finally {
            other.stop(0)
        }
    }

    @Test
    fun aCancelClosesTheConnectionOfAFileThatDoesNotCome() {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { silent ->
            silent.soTimeout = 5_000
            val url = "http://127.0.0.1:${silent.localPort}/Subtitles/3/Stream.srt"
            val scope = CoroutineScope(Dispatchers.Default)
            val read = scope.async { data.playback.subtitleFile(track(url)) }
            silent.accept().use { socket ->
                socket.soTimeout = 5_000
                read.cancel()
                // The request, then the end of the stream once the connection is closed; a read
                // timeout fails the test.
                val input = socket.getInputStream()
                while (input.read() != -1) {}
            }
        }
    }
}
