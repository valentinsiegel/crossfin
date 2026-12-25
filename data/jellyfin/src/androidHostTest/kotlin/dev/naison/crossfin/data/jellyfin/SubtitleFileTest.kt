package dev.naison.crossfin.data.jellyfin

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.SubtitleDelivery
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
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

    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = Executors.newCachedThreadPool()
            createContext("/") { exchange ->
                val playbackInfo = exchange.requestURI.path.endsWith("/PlaybackInfo")
                val bytes =
                    if (playbackInfo)
                        Json.encodeToString(PlaybackInfoResponse.serializer(), answer).toByteArray()
                    else ByteArray(0)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(if (playbackInfo) 200 else 500, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            start()
        }

    private val address = "http://127.0.0.1:${server.address.port}"

    private val data =
        JellyfinData(
                testJellyfin(),
                PreferenceDataStoreFactory.create {
                    Files.createTempDirectory("store").resolve("test.preferences_pb").toFile()
                },
                "Crossfin host test",
            )
            .also {
                runBlocking {
                    it.connection.signIn(
                        StoredAccount(
                            "s",
                            "Server",
                            address,
                            "00000000000000000000000000000001",
                            "One",
                            "t",
                        ),
                    )
                }
            }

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
        assertTrue(url.endsWith("&ApiKey=t"), url)
        assertFalse(inside.picture)
        assertNull(picture.fileUrl)
        assertTrue(picture.picture)
        assertNull(external.fileUrl, "a file already")
        assertFalse(external.picture)
    }
}
