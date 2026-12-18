package dev.naison.crossfin.ui.player

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The playback settings, at the value drawn on their Settings board: Settings are not built yet, and
 * "the value drawn on the Settings boards is the default" (HandSettings).
 */
internal object PlaybackDefaults {
    /** "Jump length" (SetJump): 10 seconds. */
    val JumpLength: Duration = 10.seconds

    /** "Resume a little earlier" (SetResume): Off. */
    val ResumeEarlier: Duration = Duration.ZERO

    /**
     * "Video quality" (SetQuality): Auto, so the app sets no limit of its own. Bits per second: the
     * highest choice of jellyfin-androidtv (200 Mbps), above the 120 Mbps of the board's list.
     */
    const val MAX_BITRATE = 200_000_000

    /** "Sound output" (SetAudioOut): Passthrough, not Stereo, so up to 8 channels as jellyfin-androidtv. */
    const val MAX_AUDIO_CHANNELS = 8

    /**
     * "PGS subtitles" (SetAdv): On, read by the player. "ASS subtitles": Off, so ASS is not in the
     * player's formats and the server draws it into the video (it cannot convert ASS to text).
     * "Burn subtitles into the video": Off, as the data layer asks.
     */
    const val PGS_SUBTITLES = true

    /** "Software decoding" (SetAdvMid): On. H.264 level, HEVC level, HDR formats: Auto, what the TV reports. */
    const val SOFTWARE_DECODING = true

    // Subtitle look (SetSubs): text size Medium, colour White, background None, position Low. Sizes
    // in board px, from the player boards: 40 px text, its line ends 92 px above the bottom of the
    // screen (PlPlaying), 268 px while the controls show (PlControls).
    const val SUBTITLE_TEXT_SIZE = 40
    const val SUBTITLE_BOTTOM = 92
    const val SUBTITLE_BOTTOM_RAISED = 268
}
