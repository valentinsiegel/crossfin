package dev.naison.crossfin.data.jellyfin

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.AdvancedSettings
import dev.naison.crossfin.core.AudioSettings
import dev.naison.crossfin.core.Conversion
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.SoundOutput
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlinx.coroutines.runBlocking

/** The PlaybackInfo request of [JellyfinPlayback.prepare], read by a fake server on localhost. */
class PrepareRequestTest {
    init {
        useAndroidLog()
    }

    private val itemId = "00000000000000000000000000000002"
    private val bodies = mutableListOf<String>()

    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = Executors.newCachedThreadPool()
            createContext("/") { exchange ->
                if (exchange.requestURI.path.endsWith("/PlaybackInfo")) {
                    val body = exchange.requestBody.readBytes().decodeToString()
                    synchronized(bodies) { bodies += body }
                }
                // The answer does not matter: only the request is read.
                exchange.answer(500, "")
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
        data.connection.signOut()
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
            emptySet(),
        )

    /** The flags of the request, by name: "EnableDirectPlay" to "false". */
    private fun flags(convert: Conversion?): Map<String, String> {
        runBlocking {
            data.playback.prepare(itemId, Duration.ZERO, null, null, capabilities, convert)
        }
        val body = synchronized(bodies) { bodies.single() }
        return FLAGS.associateWith {
            Regex("\"$it\":(true|false)").find(body)?.groupValues?.get(1) ?: "absent"
        }
    }

    private fun expected(
        directPlay: Boolean,
        directStream: Boolean,
        videoCopy: Boolean,
        audioCopy: Boolean,
    ) =
        FLAGS.zip(listOf(directPlay, directStream, videoCopy, audioCopy, true).map { "$it" })
            .toMap()

    @Test
    fun anOrdinaryPlanAllowsEverything() {
        assertEquals(expected(true, true, true, true), flags(null))
    }

    @Test
    fun aFullConversionCopiesNothing() {
        assertEquals(expected(false, false, false, false), flags(Conversion.All))
    }

    @Test
    fun aSoundConversionStillCopiesTheVideo() {
        assertEquals(expected(false, false, true, false), flags(Conversion.Sound))
    }

    /** "Burn subtitles into the video" and "Sound output" Stereo are read for each playback. */
    @Test
    fun settingsAreReadForEachPlayback() {
        fun body(): String {
            runBlocking {
                data.playback.prepare(itemId, Duration.ZERO, null, null, capabilities, null)
            }
            return synchronized(bodies) { bodies.last() }
        }
        val before = body()
        assertTrue(
            "\"AlwaysBurnInSubtitleWhenTranscoding\":false" in before &&
                "\"MaxAudioChannels\":6" in before,
            before,
        )
        runBlocking {
            data.settings.setAdvanced(AdvancedSettings(burnSubtitles = true))
            data.settings.setAudio(AudioSettings(soundOutput = SoundOutput.Stereo))
        }
        val after = body()
        assertTrue(
            "\"AlwaysBurnInSubtitleWhenTranscoding\":true" in after &&
                "\"MaxAudioChannels\":2" in after,
            after,
        )
    }

    private companion object {
        val FLAGS =
            listOf(
                "EnableDirectPlay",
                "EnableDirectStream",
                "AllowVideoStreamCopy",
                "AllowAudioStreamCopy",
                "EnableTranscoding",
            )
    }
}
