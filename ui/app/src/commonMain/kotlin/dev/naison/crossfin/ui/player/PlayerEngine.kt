package dev.naison.crossfin.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.PlayerCapabilities
import kotlin.time.Duration

/** The platform's video player. Call it from the main thread; [Listener] is called there too. */
interface PlayerEngine {
    /** What this device plays, for [dev.naison.crossfin.core.PlaybackRepository.prepare]. */
    val capabilities: PlayerCapabilities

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

    /** Switches to the audio track [index] of the file of a direct-play [plan]. False when the file has none. */
    fun selectAudio(plan: PlaybackPlan, index: Int): Boolean

    /**
     * Shows the subtitle [index] of [plan], or none. Only for a subtitle in the stream
     * ([dev.naison.crossfin.core.SubtitleDelivery.Embedded]) or one already loaded with [open]. False when there is none.
     */
    fun selectSubtitle(plan: PlaybackPlan, index: Int?): Boolean

    fun release()

    interface Listener {
        fun onState(state: EngineState)

        /** Playing or paused, asked by [play] and [pause] or done by the system (audio focus, headphones). */
        fun onPlaying(playing: Boolean)

        /** Playback failed; the engine stopped. */
        fun onError()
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
@Composable
internal expect fun rememberEngineFactory(): () -> PlayerEngine

/** The video of [engine]. [keepScreenOn] while playing. */
@Composable
internal expect fun VideoSurface(engine: PlayerEngine, keepScreenOn: Boolean, modifier: Modifier = Modifier)

/**
 * The subtitles of [engine]. [raised]: the controls are on screen, so the subtitles sit higher
 * (boards PlPlaying, PlControls).
 */
@Composable
internal expect fun Subtitles(engine: PlayerEngine, raised: Boolean, modifier: Modifier = Modifier)
