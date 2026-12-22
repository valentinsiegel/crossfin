package dev.naison.crossfin.ui.player

import android.content.Context
import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.os.Build
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.StreamKey
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.playlist.HlsMultivariantPlaylist
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser
import dev.naison.crossfin.core.Conversion
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.SubtitleTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * [PlayerEngine] on Media3 ExoPlayer. Audio focus and "becoming noisy" (headphones unplugged) are
 * Media3's own handling. Tracks of a file are matched to the server's streams with [matchTrack].
 *
 * A subtitle in a separate text file is not given to the player: the engine reads and parses it
 * itself into [externalCues], which [Subtitles] draws at the playing position minus [subtitleDelay].
 * Media3 1.11.1 has no subtitle offset, and the player hands out cues only when they are due, which
 * cannot show them earlier. Logs never hold URLs: they carry the access token.
 *
 * [silent]: no audio track is ever played, the choices are kept (debug builds, [silentPlayback]).
 */
@OptIn(UnstableApi::class)
internal class ExoPlayerEngine(private val context: Context, private val silent: Boolean = false) : PlayerEngine {
    override suspend fun capabilities() = capabilitiesOf(context).await()

    val player: ExoPlayer = ExoPlayer.Builder(context)
        // As jellyfin-androidtv 0.20.2 with its default "Prefer FFmpeg" off: the FFmpeg sound decoder comes after the
        // TV's decoders and passthrough, for what they cannot play (DTS, TrueHD).
        .setRenderersFactory(
            DefaultRenderersFactory(context).setEnableDecoderFallback(true).setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON),
        )
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        .setHandleAudioBecomingNoisy(true)
        .build()

    override var listener: PlayerEngine.Listener? = null

    /** The cues of the separate subtitle file shown, sorted by start; null when none is shown. */
    var externalCues: List<CuesWithTiming>? by mutableStateOf(null)
        private set

    override var subtitleDelay: Duration by mutableStateOf(Duration.ZERO)

    override var nightMode = false
        set(value) {
            if (field == value) return
            field = value
            applyNightMode()
        }

    /** The night mode's effect on the player's audio session, while [nightMode] is on. */
    private var nightEffect: AudioEffect? = null

    private val scope = MainScope()
    private var externalUrl: String? = null
    private var subtitleLoad: Job? = null

    /** The plan whose tracks are selected once the file's tracks are known: the last one given to [open] or [selectSubtitle] until then. */
    internal var pending: PlaybackPlan? = null
        private set

    /** Ready waits for the first picture after [open], so that no black frame shows. */
    private var waitingFirstFrame = false
    private var openedAt = 0L

    init {
        if (silent) player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true).build()
        player.addListener(
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_BUFFERING -> listener?.onState(EngineState.Loading)
                        Player.STATE_READY -> if (!waitingFirstFrame || !hasVideo()) {
                            waitingFirstFrame = false
                            listener?.onState(EngineState.Ready)
                        }
                        Player.STATE_ENDED -> listener?.onState(EngineState.Ended)
                        // After a stop or an error, which are told elsewhere.
                        Player.STATE_IDLE -> Unit
                    }
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    listener?.onPlaying(playWhenReady)
                }

                override fun onPlayerError(error: PlaybackException) {
                    Log.w(TAG, "playback error ${error.errorCodeName}")
                    listener?.onError(conversion(error))
                }

                override fun onTracksChanged(tracks: Tracks) {
                    val plan = pending ?: return
                    if (tracks.isEmpty) return
                    pending = null
                    if (!plan.isTranscoded) plan.audioIndex?.let { selectAudio(plan, it) }
                    val subtitle = plan.subtitleTracks.firstOrNull { it.index == plan.subtitleIndex }
                    if (subtitle?.delivery == SubtitleDelivery.Embedded && !selectSubtitle(plan, plan.subtitleIndex)) {
                        Log.w(TAG, "subtitle track not found")
                        listener?.onSubtitleFailed()
                    }
                }

                override fun onAudioSessionIdChanged(audioSessionId: Int) = applyNightMode()

                override fun onRenderedFirstFrame() {
                    Log.d(TAG, "first frame ${System.currentTimeMillis() - openedAt} ms after open")
                    if (waitingFirstFrame && player.playbackState == Player.STATE_READY) {
                        waitingFirstFrame = false
                        listener?.onState(EngineState.Ready)
                    }
                    waitingFirstFrame = false
                }
            },
        )
    }

    private fun hasVideo() = player.currentTracks.groups.any { it.type == C.TRACK_TYPE_VIDEO && it.isSelected }

    override val position: Duration get() = player.currentPosition.milliseconds

    override fun open(plan: PlaybackPlan, start: Duration, play: Boolean) {
        val subtitle = plan.subtitleTracks.firstOrNull { it.index == plan.subtitleIndex }
        pending = plan
        // Only a subtitle in the stream is the player's; a separate file is read here, one drawn by the server is in the picture.
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverrides()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, subtitle?.delivery != SubtitleDelivery.Embedded)
            .build()
        showExternal(subtitle?.takeIf { it.delivery == SubtitleDelivery.External })
        openedAt = System.currentTimeMillis()
        waitingFirstFrame = true
        val item = MediaItem.Builder().setUri(plan.url)
        if (plan.isTranscoded) {
            // The first variant of the server's playlist is the stream it built for this TV's formats. For an HDR
            // video it copies, the server lists re-encoded SDR variants after it at the same bitrate, for players
            // that cannot say what they play (DynamicHlsHelper, 12.4); Media3 started on a re-encoded one.
            item.setMimeType(MimeTypes.APPLICATION_M3U8).setStreamKeys(listOf(StreamKey(HlsMultivariantPlaylist.GROUP_INDEX_VARIANT, 0)))
        }
        player.setMediaItem(item.build(), start.inWholeMilliseconds)
        player.playWhenReady = play
        player.prepare()
        Log.d(TAG, "open ${plan.method} ${plan.container}, video ${plan.source.video?.codec}")
    }

    override fun play() {
        player.play()
    }

    override fun pause() {
        player.pause()
    }

    override fun seekTo(position: Duration) = player.seekTo(position.inWholeMilliseconds)

    override fun setSpeed(speed: Float) = player.setPlaybackSpeed(speed)

    override val speed: Float get() = player.playbackParameters.speed

    override fun selectAudio(plan: PlaybackPlan, index: Int): Boolean {
        val streams = plan.audioTracks.sortedBy { it.index }
        val wanted = streams.firstOrNull { it.index == index } ?: return false
        val groups = groups(C.TRACK_TYPE_AUDIO)
        val found = matchTrack(streams.indexOf(wanted), streams.size, groups.map { it.toEngineTrack() }) {
            it.matches(wanted.language, AUDIO_MIMES[wanted.codec?.lowercase()], wanted.channels, wanted.title)
        }
        val group = found?.let(groups::get)?.takeIf { it.isSupported }
        if (group == null) {
            Log.w(TAG, "audio $index not matched among ${groups.size} tracks")
            return false
        }
        select(group)
        return true
    }

    override fun selectSubtitle(plan: PlaybackPlan, index: Int?): Boolean {
        val track = plan.subtitleTracks.firstOrNull { it.index == index }
        // Before the file's tracks are known, as after open: selected once they are.
        val waiting = pending != null || player.currentTracks.isEmpty
        if (waiting) pending = plan
        if (track == null || track.delivery != SubtitleDelivery.Embedded) {
            disableText()
            showExternal(track?.takeIf { it.delivery == SubtitleDelivery.External })
            return index == null || track?.delivery == SubtitleDelivery.External
        }
        showExternal(null)
        if (waiting) return true
        val streams = plan.subtitleTracks.filter { !it.isExternalFile }.sortedBy { it.index }
        val groups = groups(C.TRACK_TYPE_TEXT)
        val found = matchTrack(streams.indexOf(track), streams.size, groups.map { it.toEngineTrack() }) {
            it.matches(track.language, SUBTITLE_MIMES[track.codec?.lowercase()], null, track.title)
        }
        val group = found?.let(groups::get)?.takeIf { it.isSupported } ?: return false
        select(group)
        return true
    }

    private fun disableText() {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
    }

    /** Reads and parses the separate subtitle file [track]; a failure goes to [PlayerEngine.Listener.onSubtitleFailed]. */
    private fun showExternal(track: SubtitleTrack?) {
        val url = track?.url
        // A new plan of the same item (quality, audio) keeps the same file: its cues stay.
        if (url != null && url == externalUrl && (externalCues != null || subtitleLoad?.isActive == true)) {
            if (externalCues != null) listener?.onSubtitleLoaded()
            return
        }
        subtitleLoad?.cancel()
        externalCues = null
        externalUrl = url
        if (url == null) return
        // The server's file of a track in the video takes long the first time; a file of its own answers at once.
        val readTimeout = if (url == track.fileUrl) SUBTITLE_READ_TIMEOUT_MS else TIMEOUT_MS
        subtitleLoad = scope.launch {
            val cues = runCatching { download(url, readTimeout).let { withContext(Dispatchers.IO) { parseSubtitles(it, track.urlFormat) } } }.getOrNull()
            ensureActive()
            if (cues == null) {
                externalUrl = null
                Log.w(TAG, "subtitle file ${track.urlFormat} not loaded")
                listener?.onSubtitleFailed()
            } else {
                externalCues = cues
                listener?.onSubtitleLoaded()
            }
        }
    }

    private fun groups(type: Int) = player.currentTracks.groups.filter { it.type == type }

    private fun select(group: Tracks.Group) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(group.type, silent && group.type == C.TRACK_TYPE_AUDIO)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .build()
    }

    override fun stop() {
        subtitleLoad?.cancel()
        externalUrl = null
        externalCues = null
        player.stop()
    }

    override fun release() {
        scope.cancel()
        nightEffect?.release()
        nightEffect = null
        player.release()
    }

    /**
     * jellyfin-androidtv's applyAudioNightmode (VideoManagerHelper.kt): a limiter at −24 dB, ratio 10, on all
     * channels, and a slight boost of the middle bands, on the player's audio session; before Android 9, its
     * equalizer alone. Sound sent untouched to the receiver (passthrough) does not go through it.
     */
    private fun applyNightMode() {
        nightEffect?.release()
        nightEffect = null
        val session = player.audioSessionId
        if (!nightMode || session == C.AUDIO_SESSION_ID_UNSET) return
        nightEffect = try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                Equalizer(0, session).apply {
                    listOf<Short>(0, 2, 3, 2, 0).forEachIndexed { band, level -> setBandLevel(band.toShort(), level) }
                    enabled = true
                }
            } else DynamicsProcessing(0, session, null).apply {
                setLimiterAllChannelsTo(DynamicsProcessing.Limiter(true, true, 1, 30f, 300f, 10f, -24f, 3f))
                setPreEqAllChannelsTo(
                    DynamicsProcessing.Eq(true, true, 5).apply {
                        listOf(0f, 0.02f, 0.03f, 0.02f, 0f).forEachIndexed { band, gain -> getBand(band).gain = gain }
                    },
                )
                enabled = true
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "night mode unavailable: ${e.javaClass.simpleName}")
            null
        }
    }

    private companion object {
        const val TAG = "CrossfinPlayer"

        /** DefaultHttpDataSource's own timeouts. */
        const val TIMEOUT_MS = 8_000

        /**
         * The server answers a subtitle file of a track in the video once it has read that track out of the whole
         * file (SubtitleEncoder, 12.4), then keeps it: more than 2 minutes the first time for a film on the test
         * server, at once after.
         */
        const val SUBTITLE_READ_TIMEOUT_MS = 300_000
    }

    /** A cancel closes the connection: a blocked read does not see a cancel by itself. */
    private suspend fun download(url: String, readTimeout: Int): ByteArray = coroutineScope {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = readTimeout
        val read = async(Dispatchers.IO) { connection.inputStream.use { it.readBytes() } }
        try {
            read.await()
        } finally {
            // Off the main thread: closing a TLS connection writes to the network (close_notify).
            withContext(NonCancellable + Dispatchers.IO) { connection.disconnect() }
        }
    }
}

/**
 * The stream a failed playback needs from the server. None when the server could not be reached. The sound alone
 * when the error comes from the sound: an audio output error (5xxx), or a renderer error on an audio format, as
 * Moonfin tells them apart (Media3 1.11.1 has no renderer type on its errors). Anything else, the server's own
 * errors (HTTP status) included: video and sound.
 */
@OptIn(UnstableApi::class)
internal fun conversion(error: PlaybackException): Conversion? = when {
    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> null
    error.errorCode in AUDIO_TRACK_ERRORS -> Conversion.Sound
    error is ExoPlaybackException && error.type == ExoPlaybackException.TYPE_RENDERER &&
        MimeTypes.isAudio(error.rendererFormat?.sampleMimeType) -> Conversion.Sound
    else -> Conversion.All
}

private val AUDIO_TRACK_ERRORS = PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED..PlaybackException.ERROR_CODE_AUDIO_TRACK_OFFLOAD_INIT_FAILED

/** A Media3 track as [matchTrack] compares it. [language] is Media3's normalised code ("en"). */
internal data class EngineTrack(val language: String?, val mime: String?, val channels: Int?, val label: String?) {
    /** Every fact both sides know is the same. [serverLanguage] is the server's ISO 639-2 code ("eng", "fre"). */
    @OptIn(UnstableApi::class)
    fun matches(serverLanguage: String?, mime: String?, channels: Int?, title: String?): Boolean {
        val wanted = serverLanguage?.let { androidx.media3.common.util.Util.normalizeLanguageCode(it) }
        return (wanted == null || language == null || wanted.equals(language, ignoreCase = true)) &&
            (mime == null || this.mime == null || mime.equals(this.mime, ignoreCase = true)) &&
            (channels == null || this.channels == null || channels == this.channels) &&
            (title == null || label == null || title == label)
    }
}

/**
 * Which of [tracks] (Media3's tracks of one type in the file) is the server's stream number [ordinal] of [count]
 * (the server's streams of that type in the file, in order). By order when Media3 shows as many tracks as the
 * server lists; else the one track that [matches], since Media3 skips tracks it cannot read and can add some
 * (a CEA-608 track of a TS file). Null when none or several match: better a failed change than a wrong track.
 */
internal fun matchTrack(ordinal: Int, count: Int, tracks: List<EngineTrack>, matches: (EngineTrack) -> Boolean): Int? {
    if (ordinal < 0) return null
    if (tracks.size == count) return ordinal
    return tracks.indices.filter { matches(tracks[it]) }.singleOrNull()
}

@OptIn(UnstableApi::class)
private fun Tracks.Group.toEngineTrack(): EngineTrack {
    val format = getTrackFormat(0)
    // Text read during extraction shows as Media3 cues, with the file's own format in codecs.
    val mime = if (format.sampleMimeType == MimeTypes.APPLICATION_MEDIA3_CUES) format.codecs else format.sampleMimeType
    return EngineTrack(format.language, mime, format.channelCount.takeIf { it != Format.NO_VALUE }, format.label)
}

private val AUDIO_MIMES = mapOf(
    "aac" to MimeTypes.AUDIO_AAC, "ac3" to MimeTypes.AUDIO_AC3, "eac3" to MimeTypes.AUDIO_E_AC3, "dts" to MimeTypes.AUDIO_DTS,
    "dca" to MimeTypes.AUDIO_DTS, "truehd" to MimeTypes.AUDIO_TRUEHD, "flac" to MimeTypes.AUDIO_FLAC, "mp3" to MimeTypes.AUDIO_MPEG,
    "opus" to MimeTypes.AUDIO_OPUS, "vorbis" to MimeTypes.AUDIO_VORBIS,
)

private val SUBTITLE_MIMES = mapOf(
    "subrip" to MimeTypes.APPLICATION_SUBRIP, "srt" to MimeTypes.APPLICATION_SUBRIP, "ass" to MimeTypes.TEXT_SSA, "ssa" to MimeTypes.TEXT_SSA,
    "webvtt" to MimeTypes.TEXT_VTT, "pgssub" to MimeTypes.APPLICATION_PGS, "dvdsub" to MimeTypes.APPLICATION_VOBSUB,
    "dvbsub" to MimeTypes.APPLICATION_DVBSUBS,
)

/** The cues of a subtitle file in [format] ("srt", "vtt"…), with Media3's own parsers. */
@OptIn(UnstableApi::class)
internal fun parseSubtitles(bytes: ByteArray, format: String?): List<CuesWithTiming> {
    val mime = when (format?.lowercase()) {
        "vtt", "webvtt" -> MimeTypes.TEXT_VTT
        "ttml" -> MimeTypes.APPLICATION_TTML
        "ass", "ssa" -> MimeTypes.TEXT_SSA
        else -> MimeTypes.APPLICATION_SUBRIP
    }
    val parser = DefaultSubtitleParserFactory().create(Format.Builder().setSampleMimeType(mime).build())
    val cues = mutableListOf<CuesWithTiming>()
    parser.parse(bytes, SubtitleParser.OutputOptions.allCues()) { cues += it }
    return cues.sortedBy { it.startTimeUs }
}

/**
 * The cues of a parsed subtitle file over time. [at] finds the cues shown at a time by a binary search of the
 * times where they change, and says how long they stay the same, so that nothing is done until then.
 */
@OptIn(UnstableApi::class)
internal class CueTimeline(private val cues: List<CuesWithTiming>) {
    /** A cue with no end lasts until the next one starts. */
    private val ends = cues.mapIndexed { i, cue ->
        if (cue.durationUs == C.TIME_UNSET) cues.getOrNull(i + 1)?.startTimeUs ?: Long.MAX_VALUE else cue.endTimeUs
    }
    private val changes = (cues.map { it.startTimeUs } + ends).distinct().sorted().toLongArray()

    /** The cues shown at [timeUs], the same from [Shown.from] until [Shown.until]. */
    fun at(timeUs: Long): Shown {
        val i = changes.binarySearch(timeUs).let { if (it >= 0) it else -it - 2 }
        val shown = cues.indices.filter { cues[it].startTimeUs <= timeUs && timeUs < ends[it] }.flatMap { cues[it].cues }
        return Shown(shown, if (i < 0) Long.MIN_VALUE else changes[i], changes.getOrNull(i + 1) ?: Long.MAX_VALUE)
    }

    class Shown(val cues: List<androidx.media3.common.text.Cue>, val from: Long, val until: Long)
}
