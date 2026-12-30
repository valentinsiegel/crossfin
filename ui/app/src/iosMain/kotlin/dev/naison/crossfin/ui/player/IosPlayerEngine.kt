package dev.naison.crossfin.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.Conversion
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PictureFit
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.SubtitlePosition
import dev.naison.crossfin.core.SubtitleSettings
import dev.naison.crossfin.core.SubtitleTrack
import dev.naison.crossfin.core.log
import dev.naison.crossfin.ui.LocalOnVideo
import dev.naison.crossfin.ui.design.bp
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit
import kotlin.time.TimeSource
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIApplication

/**
 * [PlayerEngine] on a [NativePlayer]. Tracks of a file are matched to the server's streams with
 * [matchTrack].
 *
 * A subtitle in a separate text file is asked from the server here ([subtitleFile]) and given to
 * the player, which reads it. The player hands back the text subtitles as cues: [Subtitles] draws
 * them at the player's time, those of a separate file at its position minus [subtitleDelay]. The
 * player draws the subtitles that are images itself.
 *
 * [capabilities]: what this device plays ([toCapabilities]).
 */
internal class IosPlayerEngine(
    private val native: NativePlayer,
    private val capabilities: PlayerCapabilities,
    private val subtitleFile: suspend (SubtitleTrack) -> Outcome<ByteArray>,
    private val coroutines: AppCoroutines,
) : PlayerEngine, NativePlayerListener {
    override var listener: PlayerEngine.Listener? = null

    override var subtitleDelay: Duration by mutableStateOf(Duration.ZERO)

    override var speed = 1f
        private set

    /** The text subtitles the player has read of the track or file shown. */
    private var cues: List<NativeCue> by mutableStateOf(emptyList())

    /** [cues] are those of a separate file. */
    private var cuesOfFile = false

    /** The plan opened, until [stop]. */
    private var plan: PlaybackPlan? = null

    /**
     * The plan whose tracks are selected once its video shows: the last one given to [open] or
     * [selectSubtitle] until then.
     */
    private var pending: PlaybackPlan? = null

    /** The video of [plan] has shown: the player knows the tracks and the position. */
    private var ready = false
    private var ended = false

    /** Playing or paused, as last asked or told by the player. */
    private var play = false

    /** The position while the player has none: before the video shows and after [stop]. */
    private var kept = Duration.ZERO
    private var audio = emptyList<NativeTrack>()
    private var subtitles = emptyList<NativeTrack>()
    private var file: SubtitleFile? = null
    private var fileLoad: Job? = null
    private var stall: Job? = null
    private var openedAt = TimeSource.Monotonic.markNow()

    init {
        native.listener = this
    }

    override suspend fun capabilities() = capabilities

    @Composable
    override fun Video(keepScreenOn: Boolean, fit: PictureFit) {
        // The app turns an iPhone to landscape and hides the status bar.
        val onVideo = LocalOnVideo.current
        DisposableEffect(onVideo) {
            onVideo(true)
            onDispose { onVideo(false) }
        }
        DisposableEffect(keepScreenOn) {
            UIApplication.sharedApplication.idleTimerDisabled = keepScreenOn
            onDispose { UIApplication.sharedApplication.idleTimerDisabled = false }
        }
        UIKitView(
            factory = { native.view },
            modifier = Modifier.fillMaxSize(),
            update = { native.fit = fit },
            // The player's screen takes every touch.
            properties = UIKitInteropProperties(interactionMode = null),
        )
    }

    @Composable
    override fun Subtitles(bottom: Int, look: SubtitleSettings) {
        val cues = cues
        var shown by remember { mutableStateOf(emptyList<NativeCue>()) }
        LaunchedEffect(cues) {
            shown = emptyList()
            if (cues.isEmpty()) return@LaunchedEffect
            var now: ShownCues? = null
            while (true) {
                // Each frame while playing; while paused, often enough to follow a seek.
                if (play) withFrameMillis {} else delay(PAUSED_CHECK)
                val time = subtitleTime()
                if (now != null && time >= now.from && time < now.until) continue
                now = cues.shownAt(time)
                shown = stackCues(now.cues)
            }
        }
        Box(Modifier.fillMaxSize()) { shown.forEach { TextCue(it, bottom, look) } }
    }

    /**
     * The time [cues] are compared with. A separate file counts from the start of the video, and
     * [subtitleDelay] moves it; a track of the file counts as the file does.
     */
    internal fun subtitleTime(): Double =
        if (cuesOfFile) native.position - subtitleDelay.toDouble(DurationUnit.SECONDS)
        else native.cueTime

    override val position: Duration
        get() {
            if (ready) kept = native.position.seconds
            return kept
        }

    override fun open(plan: PlaybackPlan, start: Duration, play: Boolean) {
        stall?.cancel()
        this.plan = plan
        pending = plan
        ready = false
        ended = false
        this.play = play
        kept = start
        audio = emptyList()
        subtitles = emptyList()
        showCues(emptyList(), ofFile = false)
        openedAt = TimeSource.Monotonic.markNow()
        native.open(
            plan.url,
            mapOf("Authorization" to plan.authorization.reveal()),
            start.toDouble(DurationUnit.SECONDS),
            play,
            plan.audioIndex?.takeIf { !plan.isTranscoded }?.let(plan::fileStream),
        )
        showFile(plan.subtitleTrack?.takeIf { it.delivery == SubtitleDelivery.External })
        log("open ${plan.method} ${plan.container}, video ${plan.source.video?.codec}")
    }

    // The player tells a change only once the stream is open: what is asked is told at once.
    override fun play() {
        native.play()
        onPlaying(true)
    }

    override fun pause() {
        native.pause()
        onPlaying(false)
    }

    override fun seekTo(position: Duration) {
        // A player that reached the end stays there: the plan is opened again.
        val plan = plan
        if (ended && plan != null) return open(plan, position, play)
        if (!ready) kept = position
        native.seek(position.toDouble(DurationUnit.SECONDS))
    }

    override fun setSpeed(speed: Float) {
        this.speed = speed
        native.setSpeed(speed)
    }

    override fun selectAudio(plan: PlaybackPlan, index: Int): Boolean {
        val streams = plan.audioTracks.sortedBy { it.index }
        val wanted = streams.firstOrNull { it.index == index } ?: return false
        val found =
            matchTrack(streams.indexOf(wanted), streams.size, audio) {
                it.matches(wanted.language, wanted.codec, wanted.channels)
            }
        if (found == null) {
            log("audio $index not matched among ${audio.size} tracks")
            return false
        }
        native.selectAudio(audio[found].id)
        return true
    }

    override fun selectSubtitle(plan: PlaybackPlan, index: Int?): Boolean {
        val track = plan.subtitleTracks.firstOrNull { it.index == index }
        // Before the video shows, as after open: selected once it does.
        if (!ready) pending = plan
        if (track == null || track.delivery != SubtitleDelivery.Embedded) {
            if (ready) native.selectSubtitle(null)
            showCues(emptyList(), ofFile = false)
            showFile(track?.takeIf { it.delivery == SubtitleDelivery.External })
            return index == null || track?.delivery == SubtitleDelivery.External
        }
        showFile(null)
        if (!ready) return true
        val streams = plan.subtitleTracks.filter { !it.isExternalFile }.sortedBy { it.index }
        val found =
            matchTrack(streams.indexOf(track), streams.size, subtitles) {
                it.matches(track.language, track.codec, null)
            } ?: return false
        showCues(emptyList(), ofFile = false)
        native.selectSubtitle(subtitles[found].id)
        return true
    }

    /**
     * Asks the server for the separate subtitle file [track] and gives it to the player once the
     * video shows; a failure goes to [PlayerEngine.Listener.onSubtitleFailed].
     */
    private fun showFile(track: SubtitleTrack?) {
        val url = track?.url
        val known = file
        // A new plan of the same item (quality, audio) keeps the same file: the player reads it
        // again, the server is not asked again.
        if (url != null && url == known?.url) {
            if (ready) known.content?.let { native.showSubtitleFile(it, known.format) }
            return
        }
        fileLoad?.cancel()
        file = null
        if (url == null) return
        val asked = SubtitleFile(url, FILE_FORMATS[track.urlFormat?.lowercase()] ?: "srt")
        file = asked
        fileLoad =
            coroutines.scope.launch {
                when (val read = subtitleFile(track)) {
                    is Outcome.Success -> {
                        val content = read.value.toData()
                        asked.content = content
                        if (ready) native.showSubtitleFile(content, asked.format)
                    }
                    is Outcome.Failure -> onSubtitleFile(read = false)
                }
            }
    }

    private fun showCues(cues: List<NativeCue>, ofFile: Boolean) {
        this.cues = cues
        cuesOfFile = ofFile
    }

    override fun stop() {
        kept = position
        ready = false
        plan = null
        pending = null
        stall?.cancel()
        fileLoad?.cancel()
        file = null
        showCues(emptyList(), ofFile = false)
        native.stop()
    }

    override fun release() {
        stop()
        native.listener = null
    }

    override fun onState(state: NativeState) {
        // A player that was stopped can still tell a state.
        if (plan == null) return
        stall?.cancel()
        when (state) {
            NativeState.Loading -> listener?.onState(EngineState.Loading)
            NativeState.Stalled -> {
                listener?.onState(EngineState.Loading)
                stall =
                    coroutines.scope.launch {
                        delay(STALL_LIMIT)
                        log("no answer from the server for $STALL_LIMIT")
                        fail(convert = null)
                    }
            }
            NativeState.Ready -> {
                ready = true
                ended = false
                selectPending()
                listener?.onState(EngineState.Ready)
            }
            NativeState.Ended -> {
                ended = true
                listener?.onState(EngineState.Ended)
            }
        }
    }

    /** The video of the plan opened shows for the first time: its tracks and the speed are set. */
    private fun selectPending() {
        val plan = pending ?: return
        pending = null
        log("first image ${openedAt.elapsedNow().inWholeMilliseconds} ms after open")
        if (speed != 1f) native.setSpeed(speed)
        if (!plan.isTranscoded) plan.audioIndex?.let { selectAudio(plan, it) }
        val subtitle = plan.subtitleTrack
        if (
            subtitle?.delivery == SubtitleDelivery.Embedded &&
                !selectSubtitle(plan, plan.subtitleIndex)
        ) {
            log("subtitle track not found")
            listener?.onSubtitleFailed()
        }
        file?.let { known -> known.content?.let { native.showSubtitleFile(it, known.format) } }
    }

    override fun onPlaying(playing: Boolean) {
        play = playing
        listener?.onPlaying(playing)
    }

    override fun onTracks(audio: List<NativeTrack>, subtitles: List<NativeTrack>) {
        this.audio = audio
        this.subtitles = subtitles
    }

    override fun onCues(cues: List<NativeCue>) = showCues(cues, cuesOfFile)

    override fun onSubtitleFile(read: Boolean) {
        if (read) {
            cuesOfFile = true
            listener?.onSubtitleLoaded()
        } else {
            log("subtitle file ${file?.format} not loaded")
            file = null
            listener?.onSubtitleFailed()
        }
    }

    override fun onError(error: NativeError) {
        // As for a state: an error of a player that was stopped is not told.
        if (plan == null) return
        fail(
            when (error) {
                NativeError.Unreachable -> null
                NativeError.Sound -> Conversion.Sound
                NativeError.Other -> Conversion.All
            },
        )
    }

    /** Playback stops; [position] stays the last one read. */
    private fun fail(convert: Conversion?) {
        log("playback error, convert $convert")
        stall?.cancel()
        ready = false
        plan = null
        native.stop()
        listener?.onError(convert)
    }

    private companion object {
        /**
         * How long the server may stay without answer before playback fails, as when it cannot be
         * reached: about what the Android player waits.
         */
        val STALL_LIMIT = 30.seconds
        val PAUSED_CHECK = 100.milliseconds
    }
}

/**
 * The number in the file of the stream the server numbers [index]: the server counts the streams of
 * the file in its order, after the separate subtitle files it lists before them.
 */
private fun PlaybackPlan.fileStream(index: Int) =
    index - subtitleTracks.count { it.isExternalFile && it.index < index }

/** A separate subtitle file: [content] once the server gave it. */
private class SubtitleFile(val url: String, val format: String) {
    var content: NSData? = null
}

/** The formats of a separate subtitle file, by the server's names of them. */
private val FILE_FORMATS =
    mapOf(
        "srt" to "srt",
        "subrip" to "srt",
        "vtt" to "vtt",
        "webvtt" to "vtt",
        "ass" to "ass",
        "ssa" to "ssa",
    )

/** The names a format has besides the one the server gives it, at the server or in FFmpeg. */
private val FORMAT_NAMES =
    mapOf(
        "dca" to "dts",
        "srt" to "subrip",
        "ssa" to "ass",
        "vtt" to "webvtt",
        "pgs" to "pgssub",
        "hdmv_pgs_subtitle" to "pgssub",
        "dvd_subtitle" to "dvdsub",
        "dvb_subtitle" to "dvbsub",
        "mp3float" to "mp3",
    )

private fun String.format() = lowercase().let { FORMAT_NAMES[it] ?: it }

/**
 * Every fact both sides know is the same: the server's [language] (the file's own code), [codec]
 * and [channels].
 */
private fun NativeTrack.matches(language: String?, codec: String?, channels: Int?) =
    (language == null ||
        this.language == null ||
        language.equals(this.language, ignoreCase = true)) &&
        (codec == null || codec.format() == this.codec.format()) &&
        (channels == null || this.channels == 0 || channels == this.channels)

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toData(): NSData =
    if (isEmpty()) NSData()
    else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }

/**
 * What the device plays, from what its players read. Up to 4K, which every iPhone and iPad of iOS
 * 17.4 decodes. HDR10+ plays where HDR10 does, which the data layer knows.
 */
internal fun NativeFormats.toCapabilities() =
    PlayerCapabilities(
        containers = containers.toSet(),
        videoCodecs = videoCodecs.toSet(),
        audioCodecs = audioCodecs.toSet(),
        hdrFormats =
            buildSet {
                if (hdr10) add(HdrFormat.Hdr10)
                if (hlg) add(HdrFormat.Hlg)
                if (dolbyVision) add(HdrFormat.DolbyVision)
            },
        maxWidth = 3840,
        maxHeight = 2160,
        maxAudioChannels = PlaybackDefaults.MAX_AUDIO_CHANNELS,
        maxBitrate = PlaybackDefaults.MAX_BITRATE,
        externalSubtitleFormats = subtitleFiles.toSet(),
        embeddedSubtitleFormats = subtitleStreams.toSet(),
        hlsContainer = playlistContainer,
    )

/** The cues shown at a time, the same from [from] until [until]. */
internal class ShownCues(val cues: List<NativeCue>, val from: Double, val until: Double)

internal fun List<NativeCue>.shownAt(time: Double): ShownCues {
    val changes = flatMap { listOf(it.start, it.end) }
    return ShownCues(
        filter { it.start <= time && time < it.end },
        changes.filter { it <= time }.maxOrNull() ?: Double.NEGATIVE_INFINITY,
        changes.filter { it > time }.minOrNull() ?: Double.POSITIVE_INFINITY,
    )
}

/**
 * Cues at the bottom centre with no point of their own (SubRip, most text subtitles) shown at the
 * same time, such as a dialogue and a sign, are joined into one cue, one under the other, in their
 * order.
 */
internal fun stackCues(cues: List<NativeCue>): List<NativeCue> {
    val (bottom, placed) = cues.partition { it.alignment == BOTTOM_CENTRE && it.x == null }
    if (bottom.size < 2) return cues
    return placed + bottom.first().copy(text = bottom.joinToString("\n") { it.text })
}

private const val BOTTOM_CENTRE = 2

/**
 * A text cue in the look of Settings, at the place the file gives it; at the bottom centre,
 * [bottom] board px above the bottom of the screen, when it gives none.
 */
@Composable
private fun TextCue(cue: NativeCue, bottom: Int, look: SubtitleSettings) {
    val text = cue.text.trim()
    if (text.isEmpty()) return
    SubtitleText(
        text,
        subtitleTextSize(look.size).toFloat(),
        look.colour,
        look.background,
        Modifier.layout { measurable, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val placeable = measurable.measure(Constraints(maxWidth = width))
            // On the number pad: 0 for the left column or the bottom row, 1 the middle, 2 the
            // other side.
            val column = (cue.alignment - 1) % 3
            val row = (cue.alignment - 1) / 3
            val pointX = cue.x
            val pointY = cue.y
            val x =
                if (pointX != null) width * pointX - placeable.width * column / 2.0
                else (width - placeable.width) * column / 2.0
            val y =
                when {
                    pointY != null -> height * pointY - placeable.height * (2 - row) / 2.0
                    row == 0 -> (height - bottom.bp.toPx() - placeable.height).toDouble()
                    row == 1 -> (height - placeable.height) / 2.0
                    else -> subtitleBottom(SubtitlePosition.Low).bp.toPx().toDouble()
                }
            layout(width, height) {
                placeable.place(
                    x.roundToInt().coerceIn(0, maxOf(0, width - placeable.width)),
                    y.roundToInt().coerceIn(0, maxOf(0, height - placeable.height)),
                )
            }
        },
    )
}
