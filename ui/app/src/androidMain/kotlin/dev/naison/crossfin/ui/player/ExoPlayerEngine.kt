package dev.naison.crossfin.ui.player

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.SubtitleTrack
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * [PlayerEngine] on Media3 ExoPlayer. Audio focus and "becoming noisy" (headphones unplugged) are
 * Media3's own handling. Tracks of a file are matched to the server's streams by their order: the
 * n-th audio stream of the plan is the n-th audio track of the file, and the same for subtitles in
 * the file. Logs never hold URLs: they carry the access token.
 */
@OptIn(UnstableApi::class)
internal class ExoPlayerEngine(private val context: Context) : PlayerEngine {
    override val capabilities by lazy { deviceCapabilities(context) }

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setRenderersFactory(DefaultRenderersFactory(context).setEnableDecoderFallback(true))
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        .setHandleAudioBecomingNoisy(true)
        .build()

    override var listener: PlayerEngine.Listener? = null

    /** The plan whose tracks are selected once the file's tracks are known. */
    private var pending: PlaybackPlan? = null
    private var openedAt = 0L

    init {
        player.addListener(
            object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_BUFFERING -> listener?.onState(EngineState.Loading)
                        Player.STATE_READY -> listener?.onState(EngineState.Ready)
                        Player.STATE_ENDED -> listener?.onState(EngineState.Ended)
                    }
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    listener?.onPlaying(playWhenReady)
                }

                override fun onPlayerError(error: PlaybackException) {
                    Log.w(TAG, "playback error ${error.errorCodeName}")
                    listener?.onError()
                }

                override fun onTracksChanged(tracks: Tracks) {
                    val plan = pending ?: return
                    if (tracks.isEmpty) return
                    pending = null
                    if (!plan.isTranscoded) plan.audioIndex?.let { selectAudio(plan, it) }
                    if (plan.subtitleIndex != null && !selectSubtitle(plan, plan.subtitleIndex)) Log.w(TAG, "subtitle track not found")
                }

                override fun onRenderedFirstFrame() {
                    Log.d(TAG, "first frame ${System.currentTimeMillis() - openedAt} ms after open")
                }
            },
        )
    }

    override val position: Duration get() = player.currentPosition.milliseconds

    override fun open(plan: PlaybackPlan, start: Duration, play: Boolean) {
        val subtitle = plan.subtitleTracks.firstOrNull { it.index == plan.subtitleIndex }
        val external = subtitle?.takeIf { it.delivery == SubtitleDelivery.External && it.url != null }
        val item = MediaItem.Builder()
            .setUri(plan.url)
            .setMimeType(if (plan.isTranscoded) MimeTypes.APPLICATION_M3U8 else null)
            .setSubtitleConfigurations(listOfNotNull(external?.toConfiguration()))
            .build()
        pending = plan
        // A subtitle drawn by the server, or none: no text track, even one the file marks as default.
        val text = subtitle != null && subtitle.delivery != SubtitleDelivery.BurnedIn
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverrides()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !text)
            .build()
        openedAt = System.currentTimeMillis()
        player.setMediaItem(item, start.inWholeMilliseconds)
        player.playWhenReady = play
        player.prepare()
        Log.d(TAG, "open ${if (plan.isTranscoded) "transcoded" else "direct play"} ${plan.container}, video ${plan.source.video?.codec}")
    }

    override fun play() {
        player.play()
    }

    override fun pause() {
        player.pause()
    }

    override fun seekTo(position: Duration) = player.seekTo(position.inWholeMilliseconds)

    override fun selectAudio(plan: PlaybackPlan, index: Int): Boolean {
        val ordinal = plan.audioTracks.sortedBy { it.index }.indexOfFirst { it.index == index }
        val groups = groups(C.TRACK_TYPE_AUDIO)
        val group = groups.getOrNull(ordinal)?.takeIf { it.isSupported }
        if (group == null) {
            Log.w(TAG, "audio $ordinal of ${groups.size} not playable, supported: ${groups.map { it.isSupported }}")
            return false
        }
        select(group)
        return true
    }

    override fun selectSubtitle(plan: PlaybackPlan, index: Int?): Boolean {
        if (index == null) {
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
            return true
        }
        val track = plan.subtitleTracks.firstOrNull { it.index == index } ?: return false
        val (loaded, inFile) = groups(C.TRACK_TYPE_TEXT).partition { it.getTrackFormat(0).id?.contains(EXTERNAL_ID) == true }
        val group = if (track.delivery == SubtitleDelivery.External) {
            loaded.firstOrNull()
        } else {
            val ordinal = plan.subtitleTracks.filter { !it.isExternalFile }.sortedBy { it.index }.indexOf(track)
            inFile.getOrNull(ordinal)
        }
        if (group == null || !group.isSupported) return false
        select(group)
        return true
    }

    private fun groups(type: Int) = player.currentTracks.groups.filter { it.type == type }

    private fun select(group: Tracks.Group) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(group.type, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .build()
    }

    override fun release() {
        player.release()
    }

    private fun SubtitleTrack.toConfiguration() = MediaItem.SubtitleConfiguration.Builder(Uri.parse(url))
        .setMimeType(
            when (urlFormat?.lowercase()) {
                "vtt", "webvtt" -> MimeTypes.TEXT_VTT
                "ttml" -> MimeTypes.APPLICATION_TTML
                "ass", "ssa" -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            },
        )
        .setLanguage(language)
        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
        .setId(EXTERNAL_ID)
        .build()

    private companion object {
        const val TAG = "CrossfinPlayer"
        const val EXTERNAL_ID = "crossfin-external"
    }
}
