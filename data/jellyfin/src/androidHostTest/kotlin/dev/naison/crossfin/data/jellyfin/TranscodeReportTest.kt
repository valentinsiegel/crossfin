package dev.naison.crossfin.data.jellyfin

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.SourceFacts
import dev.naison.crossfin.core.TranscodeReason
import dev.naison.crossfin.core.TranscodeReport
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/**
 * [JellyfinPlayback.transcodeReport] against a fake server on localhost: which session of the
 * device is read.
 */
class TranscodeReportTest {
    init {
        useAndroidLog()
    }

    /** The sessions the fake server answers, as JSON objects. */
    private var sessions = emptyList<String>()
    private val queries = mutableListOf<String?>()

    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = Executors.newCachedThreadPool()
            createContext("/") { exchange ->
                if (exchange.requestURI.path == "/Sessions") {
                    synchronized(queries) { queries += exchange.requestURI.rawQuery }
                    exchange.answer(200, sessions.joinToString(",", "[", "]"))
                } else {
                    exchange.answer(404, "")
                }
            }
            start()
        }

    private fun HttpExchange.answer(status: Int, body: String) {
        val bytes = body.toByteArray()
        responseHeaders.add("Content-Type", "application/json")
        sendResponseHeaders(status, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
    }

    private val data =
        JellyfinData(
                testJellyfin(),
                PreferenceDataStoreFactory.create {
                    Files.createTempDirectory("store").resolve("test.preferences_pb").toFile()
                },
                "Crossfin host test",
            )
            .also {
                val address = "http://127.0.0.1:${server.address.port}"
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

    private val plan =
        PlaybackPlan(
            itemId = "00000000000000000000000000000002",
            mediaSourceId = "source",
            playSessionId = "p1",
            url = "url",
            isTranscoded = true,
            container = "ts",
            duration = null,
            audioTracks = emptyList(),
            subtitleTracks = emptyList(),
            audioIndex = null,
            subtitleIndex = null,
            source = SourceFacts(null, null, null, null),
        )

    private fun session(mediaSourceId: String, transcoding: String?) =
        """
        {"PlayState":{"CanSeek":true,"IsPaused":false,"IsMuted":false,"RepeatMode":"RepeatNone","PlaybackOrder":"Default","MediaSourceId":"$mediaSourceId"},
        "PlayableMediaTypes":[],"UserId":"00000000000000000000000000000001","LastActivityDate":"2026-01-01T00:00:00Z",
        "LastPlaybackCheckIn":"2026-01-01T00:00:00Z","IsActive":true,"SupportsMediaControl":false,"SupportsRemoteControl":false,
        "HasCustomDeviceName":false,"SupportedCommands":[]${if (transcoding != null) ""","TranscodingInfo":$transcoding""" else ""}}
    """
            .trimIndent()

    private fun transcoding(video: String, videoDirect: Boolean) =
        """{"VideoCodec":"$video","AudioCodec":"aac","IsVideoDirect":$videoDirect,"IsAudioDirect":false,"TranscodeReasons":["AudioCodecNotSupported"]}"""

    private fun report() = runBlocking { data.playback.transcodeReport(plan) }

    @Test
    fun theSessionPlayingThePlansSourceIsReadAmongTheDevicesSessions() {
        sessions =
            listOf(
                session("other", transcoding("h264", videoDirect = false)),
                session("source", transcoding("hevc", videoDirect = true)),
            )
        assertEquals(
            Outcome.Success(
                TranscodeReport(
                    "hevc",
                    "aac",
                    videoDirect = true,
                    audioDirect = false,
                    listOf(TranscodeReason.AudioCodecNotSupported),
                ),
            ),
            report(),
        )
        val deviceId = checkNotNull(data.connection.current.value).api.deviceInfo.id
        assertEquals("deviceId=$deviceId", queries.single())
    }

    @Test
    fun bitrateChannelsProgressAndFrameRateAreRead() {
        val info =
            """{"VideoCodec":"h264","AudioCodec":"aac","IsVideoDirect":false,"IsAudioDirect":false,"Bitrate":4000000,""" +
                """"AudioChannels":2,"CompletionPercentage":38.24,"Framerate":61,"TranscodeReasons":["VideoCodecNotSupported"]}"""
        sessions = listOf(session("source", info))
        assertEquals(
            Outcome.Success(
                TranscodeReport(
                    "h264",
                    "aac",
                    false,
                    false,
                    listOf(TranscodeReason.VideoCodecNotSupported),
                    4_000_000,
                    2,
                    38.24,
                    61f,
                ),
            ),
            report(),
        )
    }

    @Test
    fun noTranscodingInfoForThePlansSourceIsNoReport() {
        sessions =
            listOf(
                session("source", transcoding = null),
                session("other", transcoding("h264", videoDirect = false)),
            )
        assertEquals(Outcome.Success(null), report())
        sessions = emptyList()
        assertEquals(Outcome.Success(null), report())
    }
}
