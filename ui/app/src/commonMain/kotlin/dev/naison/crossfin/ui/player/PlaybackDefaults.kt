package dev.naison.crossfin.ui.player

/** Values of the player that are not settings of core, as the boards draw them. */
internal object PlaybackDefaults {
    /**
     * "Video quality" (SetQuality): Auto. The boards do not say what Auto allows: the highest value
     * of the board's list, 120 Mbps, in bits per second.
     */
    const val MAX_BITRATE = 120_000_000

    /**
     * "Sound output" (SetAudioOut) Passthrough: up to 8 channels, as jellyfin-androidtv. Stereo is
     * applied by the data layer.
     */
    const val MAX_AUDIO_CHANNELS = 8

    /**
     * Where the subtitles' line ends while the controls show, in board px above the bottom of the
     * screen: 268 px (PlControls); with the chapters row, 578 px (PlayerChapters).
     */
    const val SUBTITLE_BOTTOM_RAISED = 268
    const val SUBTITLE_BOTTOM_CHAPTERS = 578
}
