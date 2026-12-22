package dev.naison.crossfin.ui.player

import dev.naison.crossfin.core.AdvancedSettings
import dev.naison.crossfin.core.DisplaySettings
import dev.naison.crossfin.core.ClockSetting

/**
 * The playback settings the player does not read yet, at the value drawn on their Settings board: "the value drawn
 * on the Settings boards is the default" (HandSettings). The settings ones are the defaults of the settings model of
 * core.
 */
internal object PlaybackDefaults {
    /**
     * "Video quality" (SetQuality): Auto. The boards do not say what Auto allows: the highest value of
     * the board's list, 120 Mbps, in bits per second.
     */
    const val MAX_BITRATE = 120_000_000

    /** "Sound output" (SetAudioOut): Passthrough, not Stereo, so up to 8 channels as jellyfin-androidtv. */
    const val MAX_AUDIO_CHANNELS = 8

    /**
     * "PGS subtitles" (SetAdv): On, read by the player. "ASS subtitles": Off, so ASS is not in the
     * player's formats and the server draws it into the video (it cannot convert ASS to text).
     * "Burn subtitles into the video": Off, as the data layer asks.
     */
    val PGS_SUBTITLES = AdvancedSettings().pgsSubtitles

    /** "Software decoding" (SetAdvMid): On. H.264 level, HEVC level, HDR formats: Auto, what the decoders report. */
    val SOFTWARE_DECODING = AdvancedSettings().softwareDecoding

    /**
     * Where the subtitles' line ends while the controls show, in board px above the bottom of the screen: 268 px
     * (PlControls); with the chapters row, 578 px (PlayerChapters).
     */
    const val SUBTITLE_BOTTOM_RAISED = 268
    const val SUBTITLE_BOTTOM_CHAPTERS = 578

    /** "Clock" (SetClock, HandNew): While browsing, so not in the player. During playback or Always would show it (PlClock). */
    val CLOCK_IN_PLAYER = DisplaySettings().clock.let { it == ClockSetting.DuringPlayback || it == ClockSetting.Always }
}
