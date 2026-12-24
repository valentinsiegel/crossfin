package dev.naison.crossfin.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.naison.crossfin.core.Conversion
import dev.naison.crossfin.core.PictureFit
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.SubtitleSettings
import kotlin.time.Duration

/** The platform's video player. Call it from the main thread; [Listener] is called there too. */
interface PlayerEngine {
    /**
     * What this device plays, for [dev.naison.crossfin.core.PlaybackRepository.prepare]. Read once
     * per process.
     */
    suspend fun capabilities(): PlayerCapabilities

    val position: Duration

    var listener: Listener?

    /**
     * Opens [plan] at [start], with its audio and subtitle selected, and plays as soon as it can
     * when [play]. Both a file and the server's HLS playlist start at zero, so the engine seeks to
     * [start] in both cases.
     */
    fun open(plan: PlaybackPlan, start: Duration, play: Boolean)

    fun play()

    fun pause()

    fun seekTo(position: Duration)

    /** Asks for a playback speed, 1 being normal. */
    fun setSpeed(speed: Float)

    /**
     * The speed the video plays at. It stays 1 when the sound goes untouched to the receiver
     * (passthrough), whatever [setSpeed] asked: the player cannot change the speed of that sound.
     */
    val speed: Float

    /**
     * Shifts the subtitles of a separate text file
     * ([dev.naison.crossfin.core.SubtitleDelivery.External]): positive shows them later. Kept from
     * one subtitle file to the next.
     */
    var subtitleDelay: Duration

    /**
     * Switches to the audio track [index] of the file of a direct-play [plan]. False when the file
     * has none.
     */
    fun selectAudio(plan: PlaybackPlan, index: Int): Boolean

    /**
     * Shows the subtitle [index] of [plan], or none: one in the stream
     * ([dev.naison.crossfin.core.SubtitleDelivery.Embedded]), or a separate file, which loads
     * meanwhile. False when the stream has none that matches.
     */
    fun selectSubtitle(plan: PlaybackPlan, index: Int?): Boolean

    /** Stops playback and lets go of the decoders; [open] can start again. */
    fun stop()

    fun release()

    interface Listener {
        fun onState(state: EngineState)

        /**
         * Playing or paused, asked by [play] and [pause] or done by the system (audio focus,
         * headphones).
         */
        fun onPlaying(playing: Boolean)

        /**
         * Playback failed; the engine stopped. [convert]: what a stream from the server must
         * re-encode to avoid the failure ([Conversion.Sound] when the sound failed); null when the
         * server could not be reached (connection failed or timed out), which no other stream
         * changes.
         */
        fun onError(convert: Conversion?)

        /**
         * The subtitles asked with [open] or [selectSubtitle] cannot show: a separate file that
         * could not be read, or one in the stream that the file does not have. Nothing shows.
         */
        fun onSubtitleFailed()

        /**
         * The separate subtitle file asked with [open] or [selectSubtitle] is read: its subtitles
         * show.
         */
        fun onSubtitleLoaded()
    }
}

enum class EngineState {
    /** Waiting for data: opening, or buffering. */
    Loading,

    /** Showing the video, playing or paused. */
    Ready,
    Ended,
}

/** Makes a new engine for each player screen. */
@Composable internal expect fun rememberEngineFactory(): () -> PlayerEngine

/**
 * The video of [engine], filling the screen as [fit] says ("Picture fit", SetFit). [keepScreenOn]
 * while playing.
 */
@Composable
internal expect fun VideoSurface(
    engine: PlayerEngine,
    keepScreenOn: Boolean,
    fit: PictureFit,
    modifier: Modifier = Modifier,
)

/**
 * The subtitles of [engine], their line ending [bottom] board px above the bottom of the screen:
 * higher while the controls show (boards PlPlaying, PlControls, PlayerChapters). Text subtitles
 * take the size, colour and background of [look] (Settings › Subtitles, [subtitleTextSize]).
 */
@Composable
internal expect fun Subtitles(
    engine: PlayerEngine,
    bottom: Int,
    look: SubtitleSettings,
    modifier: Modifier = Modifier,
)
