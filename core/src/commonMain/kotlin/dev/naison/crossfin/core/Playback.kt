package dev.naison.crossfin.core

import kotlin.time.Duration

/**
 * What the player can play, filled by the player from the device's decoders.
 * Codec and container names are Jellyfin's, in lower case: "h264", "hevc", "av1", "aac", "eac3", "mkv", "mp4", "srt"...
 */
data class PlayerCapabilities(
    val containers: Set<String>,
    val videoCodecs: Set<String>,
    val audioCodecs: Set<String>,
    val hdrFormats: Set<HdrFormat>,
    val maxWidth: Int,
    val maxHeight: Int,
    val maxAudioChannels: Int,
    /** Bits per second. */
    val maxBitrate: Int,
    /** Text formats the player loads from a separate file. The server converts other text formats to one of these. */
    val externalSubtitleFormats: Set<String>,
    /** Formats the player reads inside the video file during direct play, such as "pgssub". */
    val embeddedSubtitleFormats: Set<String>,
)

data class AudioTrack(
    val index: Int,
    /** ISO 639-2 code as the server stores it, such as "eng". */
    val language: String?,
    val title: String?,
    val codec: String?,
    val profile: String?,
    val channelLayout: String?,
    val isDefault: Boolean,
    /** The server's own label, for example "English - Dolby Digital+ - 5.1 - Default". */
    val serverLabel: String?,
)

enum class SubtitleDelivery {
    /** Loaded by the player from [SubtitleTrack.url]. */
    External,

    /** Inside the video stream; the player selects it. */
    Embedded,

    /** Needs the server to draw it into the video: call [PlaybackRepository.prepare] again with its index. */
    BurnedIn,
}

data class SubtitleTrack(
    val index: Int,
    val language: String?,
    val title: String?,
    /** Format of the stream on the server, such as "srt" or "pgssub". */
    val codec: String?,
    val isDefault: Boolean,
    val isForced: Boolean,
    /** A separate file next to the video on the server, not a stream inside it. */
    val isExternalFile: Boolean,
    val delivery: SubtitleDelivery,
    val url: String?,
    /** Format served at [url], such as "srt" or "vtt". */
    val urlFormat: String?,
    val serverLabel: String?,
)

data class PlaybackPlan(
    val itemId: String,
    val mediaSourceId: String,
    val playSessionId: String,
    val url: String,
    /** True when the server transcodes; the URL is then an HLS playlist. */
    val isTranscoded: Boolean,
    val container: String?,
    val duration: Duration?,
    val audioTracks: List<AudioTrack>,
    val subtitleTracks: List<SubtitleTrack>,
    val audioIndex: Int?,
    val subtitleIndex: Int?,
)

interface PlaybackRepository {
    /** [subtitleIndex] null means no subtitles. Null [audioIndex] lets the server choose. */
    suspend fun prepare(
        itemId: String,
        start: Duration,
        audioIndex: Int?,
        subtitleIndex: Int?,
        capabilities: PlayerCapabilities,
    ): Outcome<PlaybackPlan>

    suspend fun reportStart(plan: PlaybackPlan, position: Duration, paused: Boolean): Outcome<Unit>

    suspend fun reportProgress(plan: PlaybackPlan, position: Duration, paused: Boolean): Outcome<Unit>

    suspend fun reportStop(plan: PlaybackPlan, position: Duration): Outcome<Unit>

    /** The server stops a transcode after 60 s with neither a progress report nor a ping. */
    suspend fun ping(plan: PlaybackPlan): Outcome<Unit>
}
