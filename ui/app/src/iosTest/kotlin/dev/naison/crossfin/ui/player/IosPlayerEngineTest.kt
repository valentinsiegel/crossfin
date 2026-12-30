package dev.naison.crossfin.ui.player

import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.AudioTrack
import dev.naison.crossfin.core.Conversion
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PictureFit
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.SourceFacts
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.SubtitleTrack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSData
import platform.UIKit.UIView

/** [IosPlayerEngine] with a player that records what it is asked. */
@OptIn(ExperimentalCoroutinesApi::class)
class IosPlayerEngineTest {
    private val native = FakeNativePlayer()
    private val told = mutableListOf<String>()

    /** What the server answers for a separate subtitle file, and how many times it was asked. */
    private var fileAnswer: Outcome<ByteArray> = Outcome.Success("1".encodeToByteArray())
    private var fileAsked = 0

    private fun TestScope.engine(): IosPlayerEngine {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val engine =
            IosPlayerEngine(
                native,
                FORMATS.toCapabilities(),
                {
                    fileAsked++
                    fileAnswer
                },
                AppCoroutines(backgroundScope, dispatcher, dispatcher),
            )
        engine.listener =
            object : PlayerEngine.Listener {
                override fun onState(state: EngineState) = told.add("state $state").let {}

                override fun onPlaying(playing: Boolean) = told.add("playing $playing").let {}

                override fun onError(convert: Conversion?) = told.add("error $convert").let {}

                override fun onSubtitleFailed() = told.add("subtitle failed").let {}

                override fun onSubtitleLoaded() = told.add("subtitle loaded").let {}
            }
        return engine
    }

    /** The video of the plan opened shows: the player knows the tracks of the file. */
    private fun IosPlayerEngine.showVideo(
        audio: List<NativeTrack> = AUDIO,
        subtitles: List<NativeTrack> = SUBTITLES,
    ) {
        onTracks(audio, subtitles)
        onState(NativeState.Ready)
    }

    @Test
    fun `a file opens with its header - its start and the number of its sound in the file`() =
        runTest {
            engine().open(plan(audioIndex = 4), 90.seconds, play = true)
            // Two separate subtitle files are numbered before the streams of the file.
            assertEquals(listOf("open file {Authorization=key} 90.0 true 2"), native.asked)
        }

    @Test
    fun `a stream the server converts opens with no sound of the file`() = runTest {
        engine().open(plan(transcoded = true, audioIndex = 4), Duration.ZERO, play = false)
        assertEquals(listOf("open file {Authorization=key} 0.0 false null"), native.asked)
    }

    @Test
    fun `waiting - showing and the end are told - a server without answer as waiting`() = runTest {
        val engine = engine()
        engine.open(plan(), Duration.ZERO, play = true)
        engine.onState(NativeState.Loading)
        engine.onState(NativeState.Ready)
        engine.onState(NativeState.Stalled)
        engine.onState(NativeState.Ready)
        engine.onState(NativeState.Ended)
        assertEquals(
            listOf(
                "state Loading",
                "state Ready",
                "state Loading",
                "state Ready",
                "state Ended",
            ),
            told,
        )
    }

    @Test
    fun `a server without answer for 30 seconds fails as one out of reach`() = runTest {
        val engine = engine()
        engine.open(plan(), Duration.ZERO, play = true)
        engine.showVideo()
        native.asked.clear()
        engine.onState(NativeState.Stalled)
        advanceTimeBy(29.seconds)
        assertFalse("error null" in told)
        advanceTimeBy(2.seconds)
        assertEquals("error null", told.last())
        assertEquals(listOf("stop"), native.asked)
    }

    @Test
    fun `a server that answers again before 30 seconds does not fail`() = runTest {
        val engine = engine()
        engine.open(plan(), Duration.ZERO, play = true)
        engine.showVideo()
        engine.onState(NativeState.Stalled)
        advanceTimeBy(20.seconds)
        engine.onState(NativeState.Ready)
        advanceTimeBy(60.seconds)
        assertFalse(told.any { it.startsWith("error") })
    }

    @Test
    fun `an error says what the server must convert and stops the player`() = runTest {
        val engine = engine()
        for (error in NativeError.entries) {
            engine.open(plan(), Duration.ZERO, play = true)
            engine.showVideo()
            native.asked.clear()
            engine.onError(error)
            assertEquals(listOf("stop"), native.asked)
        }
        assertEquals(
            listOf("error null", "error Sound", "error All"),
            told.filter { it.startsWith("error") },
        )
    }

    @Test
    fun `the position is the start until the video shows - then the player's - kept after a stop or an error`() =
        runTest {
            val engine = engine()
            engine.open(plan(), 90.seconds, play = true)
            native.position = 0.0
            assertEquals(90.seconds, engine.position)
            engine.showVideo()
            native.position = 95.5
            assertEquals(95.5.seconds, engine.position)
            engine.onError(NativeError.Other)
            native.position = 0.0
            assertEquals(95.5.seconds, engine.position)
            engine.open(plan(), 95.seconds, play = true)
            engine.showVideo()
            native.position = 120.0
            engine.stop()
            native.position = 0.0
            assertEquals(120.seconds, engine.position)
        }

    @Test
    fun `a seek before the video shows is the position`() = runTest {
        val engine = engine()
        engine.open(plan(), Duration.ZERO, play = true)
        engine.seekTo(40.seconds)
        assertEquals(40.seconds, engine.position)
        assertEquals("seek 40.0", native.asked.last())
    }

    @Test
    fun `the sound and the subtitles of the plan are selected by their order in the file once the video shows`() =
        runTest {
            val engine = engine()
            engine.open(plan(audioIndex = 4, subtitleIndex = 8), Duration.ZERO, play = true)
            native.asked.clear()
            engine.showVideo()
            // Server streams 3 and 4 are the file's 1 and 2; 5, 6 and 8 are its 3, 4 and 6.
            assertEquals(listOf("audio 2", "subtitle 6"), native.asked)
            assertTrue(engine.selectAudio(plan(), 3))
            assertTrue(engine.selectSubtitle(plan(), 5))
            assertEquals(listOf("audio 1", "subtitle 3"), native.asked.takeLast(2))
        }

    @Test
    fun `a track the player does not list is found by its language and format - or not at all`() =
        runTest {
            val engine = engine()
            engine.open(plan(), Duration.ZERO, play = true)
            // The player lists one more subtitle track than the server, and one sound less.
            engine.showVideo(
                audio = listOf(NativeTrack(2, "ac3", "eng", 2)),
                subtitles = SUBTITLES + NativeTrack(9, "eia_608", null, 0),
            )
            native.asked.clear()
            assertTrue(engine.selectAudio(plan(), 4))
            assertFalse(engine.selectAudio(plan(), 3))
            assertTrue(engine.selectSubtitle(plan(), 8))
            // Two English SubRip tracks: none is chosen.
            assertFalse(engine.selectSubtitle(plan(), 5))
            assertFalse(engine.selectAudio(plan(), 7))
            assertEquals(listOf("audio 2", "subtitle 6"), native.asked)
        }

    @Test
    fun `a subtitle of the plan that the file does not have is told as failed`() = runTest {
        val engine = engine()
        engine.open(plan(subtitleIndex = 8), Duration.ZERO, play = true)
        engine.showVideo(subtitles = emptyList())
        assertTrue("subtitle failed" in told)
    }

    @Test
    fun `no subtitles asks the player for none`() = runTest {
        val engine = engine()
        engine.open(plan(subtitleIndex = 5), Duration.ZERO, play = true)
        engine.showVideo()
        assertTrue(engine.selectSubtitle(plan(), null))
        assertEquals("subtitle null", native.asked.last())
    }

    @Test
    fun `a separate file is asked from the server and given to the player once the video shows`() =
        runTest {
            val engine = engine()
            engine.open(plan(subtitleIndex = 0), Duration.ZERO, play = true)
            runCurrent()
            assertFalse(native.asked.any { it.startsWith("file") })
            engine.showVideo()
            assertEquals("file 1 srt", native.asked.last())
            engine.onSubtitleFile(read = true)
            assertEquals("subtitle loaded", told.last())
        }

    @Test
    fun `a separate file chosen while the video shows is given when the server answers`() =
        runTest {
            val engine = engine()
            engine.open(plan(), Duration.ZERO, play = true)
            engine.showVideo()
            assertTrue(engine.selectSubtitle(plan(), 1))
            assertEquals("subtitle null", native.asked.last())
            runCurrent()
            assertEquals("file 1 vtt", native.asked.last())
        }

    @Test
    fun `a separate file the server does not give - or the player cannot read - is told as failed`() =
        runTest {
            val engine = engine()
            fileAnswer = Outcome.Failure(DataError.NotFound)
            engine.open(plan(subtitleIndex = 0), Duration.ZERO, play = true)
            engine.showVideo()
            runCurrent()
            assertEquals("subtitle failed", told.last())
            assertFalse(native.asked.any { it.startsWith("file") })

            fileAnswer = Outcome.Success("1".encodeToByteArray())
            assertTrue(engine.selectSubtitle(plan(), 0))
            runCurrent()
            engine.onSubtitleFile(read = false)
            assertEquals(listOf("subtitle failed", "subtitle failed"), told.takeLast(2))
        }

    @Test
    fun `a new plan with the same separate file gives it again without asking the server`() =
        runTest {
            val engine = engine()
            engine.open(plan(subtitleIndex = 0), Duration.ZERO, play = true)
            engine.showVideo()
            runCurrent()
            engine.open(plan(transcoded = true, subtitleIndex = 0), 10.seconds, play = true)
            runCurrent()
            native.asked.clear()
            engine.showVideo(audio = emptyList(), subtitles = emptyList())
            assertEquals(listOf("file 1 srt"), native.asked)
            assertEquals(1, fileAsked)
        }

    @Test
    fun `the delay moves the subtitles of a separate file - not those of a track of the file`() =
        runTest {
            val engine = engine()
            engine.open(plan(subtitleIndex = 5), Duration.ZERO, play = true)
            engine.showVideo()
            engine.subtitleDelay = 1500.milliseconds
            native.position = 60.0
            native.cueTime = 61.0
            assertEquals(61.0, engine.subtitleTime())

            engine.selectSubtitle(plan(), 0)
            runCurrent()
            engine.onSubtitleFile(read = true)
            assertEquals(58.5, engine.subtitleTime())
            engine.subtitleDelay = (-2).seconds
            assertEquals(62.0, engine.subtitleTime())

            engine.selectSubtitle(plan(), 5)
            assertEquals(61.0, engine.subtitleTime())
        }

    @Test
    fun `the speed is given again to the player at each plan`() = runTest {
        val engine = engine()
        engine.open(plan(), Duration.ZERO, play = true)
        engine.showVideo()
        engine.setSpeed(1.5f)
        assertEquals(1.5f, engine.speed)
        engine.open(plan(), Duration.ZERO, play = true)
        native.asked.clear()
        engine.showVideo()
        assertEquals("speed 1.5", native.asked.first())
    }

    @Test
    fun `play and pause are told at once - and by the player`() = runTest {
        val engine = engine()
        engine.open(plan(), Duration.ZERO, play = true)
        engine.pause()
        engine.play()
        engine.onPlaying(false)
        assertEquals(listOf("playing false", "playing true", "playing false"), told)
        assertEquals(listOf("pause", "play"), native.asked.takeLast(2))
    }

    @Test
    fun `a seek after the end opens the plan again - playing or paused as it was`() = runTest {
        val engine = engine()
        engine.open(plan(), Duration.ZERO, play = true)
        engine.showVideo()
        engine.onPlaying(false)
        engine.onState(NativeState.Ended)
        engine.seekTo(30.seconds)
        assertEquals("open file {Authorization=key} 30.0 false 1", native.asked.last())
    }

    @Test
    fun `a state or an error the player tells after a stop or an error is not told`() = runTest {
        val engine = engine()
        engine.open(plan(), Duration.ZERO, play = true)
        engine.showVideo()
        engine.onError(NativeError.Other)
        engine.onState(NativeState.Loading)
        engine.onError(NativeError.Sound)
        assertEquals("error All", told.last())
        engine.open(plan(), Duration.ZERO, play = true)
        engine.stop()
        engine.onState(NativeState.Ready)
        engine.onError(NativeError.Sound)
        assertEquals("error All", told.last())
    }

    @Test
    fun `stop and release stop the player`() = runTest {
        val engine = engine()
        engine.open(plan(), Duration.ZERO, play = true)
        engine.stop()
        assertEquals("stop", native.asked.last())
        engine.release()
        assertEquals(null, native.listener)
    }

    @Test
    fun `the cues shown are those of the time - until the next change`() {
        val cues = listOf(cue(1.0, 3.0, "a"), cue(2.0, 4.0, "b"), cue(10.0, 11.0, "c"))
        val none = cues.shownAt(0.5)
        assertEquals(emptyList(), none.cues)
        assertEquals(1.0, none.until)
        val two = cues.shownAt(2.5)
        assertEquals(listOf("a", "b"), two.cues.map { it.text })
        assertEquals(2.0, two.from)
        assertEquals(3.0, two.until)
        val after = cues.shownAt(20.0)
        assertEquals(emptyList(), after.cues)
        assertEquals(11.0, after.from)
        assertEquals(Double.POSITIVE_INFINITY, after.until)
    }

    @Test
    fun `cues at the bottom centre are joined - one with its own place is not`() {
        val placed = cue(0.0, 1.0, "sign", alignment = 8)
        val pointed = cue(0.0, 1.0, "at a point", x = 0.5, y = 0.2)
        val joined = stackCues(listOf(cue(0.0, 1.0, "one"), placed, pointed, cue(0.0, 1.0, "two")))
        assertEquals(listOf("sign", "at a point", "one\ntwo"), joined.map { it.text })
    }

    @Test
    fun `the formats of the players are the capabilities of the device`() {
        val capabilities = FORMATS.toCapabilities()
        assertEquals(setOf("mkv"), capabilities.containers)
        assertEquals(setOf("h264", "hevc"), capabilities.videoCodecs)
        assertEquals(setOf("aac"), capabilities.audioCodecs)
        assertEquals(setOf("srt"), capabilities.externalSubtitleFormats)
        assertEquals(setOf("srt", "pgssub"), capabilities.embeddedSubtitleFormats)
        assertEquals(setOf(HdrFormat.Hdr10, HdrFormat.DolbyVision), capabilities.hdrFormats)
        assertEquals("mp4", capabilities.hlsContainer)
    }

    private companion object {
        val FORMATS =
            NativeFormats(
                containers = listOf("mkv"),
                playlistContainer = "mp4",
                videoCodecs = listOf("h264", "hevc"),
                audioCodecs = listOf("aac"),
                subtitleFiles = listOf("srt"),
                subtitleStreams = listOf("srt", "pgssub"),
                hdr10 = true,
                hlg = false,
                dolbyVision = true,
            )

        /** The tracks of the file of [plan], as a player names them. */
        val AUDIO = listOf(NativeTrack(1, "eac3", "eng", 6), NativeTrack(2, "ac3", "eng", 2))
        val SUBTITLES =
            listOf(
                NativeTrack(3, "srt", "eng", 0),
                NativeTrack(4, "srt", "eng", 0),
                NativeTrack(6, "pgssub", "spa", 0),
            )

        fun cue(
            start: Double,
            end: Double,
            text: String,
            alignment: Int = 2,
            x: Double? = null,
            y: Double? = null,
        ) = NativeCue(start, end, text, alignment, x, y)

        /**
         * A file with two separate subtitle files, which the server numbers 0 and 1, then its own
         * streams: the video 2, two sounds 3 and 4, three subtitles 5, 6 and 8.
         */
        fun plan(transcoded: Boolean = false, audioIndex: Int? = 3, subtitleIndex: Int? = null) =
            PlaybackPlan(
                itemId = "item",
                mediaSourceId = "item",
                playSessionId = "session",
                url = "file",
                authorization = Secret("key"),
                isTranscoded = transcoded,
                container = "mkv",
                duration = null,
                audioTracks = listOf(audio(3, "eac3", channels = 6), audio(4, "ac3", channels = 2)),
                subtitleTracks =
                    listOf(
                        subtitle(0, "subrip", "eng", SubtitleDelivery.External, "srt"),
                        subtitle(1, "subrip", "fre", SubtitleDelivery.External, "vtt"),
                        subtitle(5, "subrip", "eng", SubtitleDelivery.Embedded),
                        subtitle(6, "subrip", "eng", SubtitleDelivery.Embedded),
                        subtitle(8, "PGSSUB", "spa", SubtitleDelivery.Embedded),
                    ),
                audioIndex = audioIndex,
                subtitleIndex = subtitleIndex,
                source = SourceFacts("mkv", null, null, null),
            )

        fun audio(index: Int, codec: String, channels: Int) =
            AudioTrack(
                index = index,
                language = "eng",
                title = null,
                codec = codec,
                profile = null,
                channelLayout = null,
                isDefault = false,
                serverLabel = null,
                channels = channels,
                bitrate = null,
                sampleRate = null,
            )

        fun subtitle(
            index: Int,
            codec: String,
            language: String,
            delivery: SubtitleDelivery,
            format: String? = null,
        ) =
            SubtitleTrack(
                index = index,
                language = language,
                title = null,
                codec = codec,
                isDefault = false,
                isForced = false,
                isExternalFile = delivery == SubtitleDelivery.External,
                delivery = delivery,
                url = format?.let { "subtitles/$index" },
                urlFormat = format,
                serverLabel = null,
            )
    }
}

private class FakeNativePlayer : NativePlayer {
    /** What the engine asked, in order. */
    val asked = mutableListOf<String>()

    override val view: UIView
        get() = error("a test shows no video")

    override var listener: NativePlayerListener? = null
    override var position = 0.0
    override var cueTime = 0.0
    override var fit = PictureFit.Fit

    override fun open(
        url: String,
        headers: Map<String, String>,
        start: Double,
        play: Boolean,
        audio: Int?,
    ) {
        asked += "open $url $headers $start $play $audio"
    }

    override fun play() {
        asked += "play"
    }

    override fun pause() {
        asked += "pause"
    }

    override fun seek(position: Double) {
        asked += "seek $position"
    }

    override fun setSpeed(speed: Float) {
        asked += "speed $speed"
    }

    override fun selectAudio(id: Int) {
        asked += "audio $id"
    }

    override fun selectSubtitle(id: Int?) {
        asked += "subtitle $id"
    }

    override fun showSubtitleFile(content: NSData, format: String) {
        asked += "file ${content.length} $format"
    }

    override fun stop() {
        asked += "stop"
    }
}
