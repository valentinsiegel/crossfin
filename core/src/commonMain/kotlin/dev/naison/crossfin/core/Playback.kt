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
    val channels: Int?,
    /** Bits per second. */
    val bitrate: Int?,
    /** Hertz. */
    val sampleRate: Int?,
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

/**
 * What to play. Direct play ([isTranscoded] false): [url] is the file itself and the player seeks to the start
 * position. Transcoded: the server starts the stream at that position. To change the audio track, or to show a
 * [SubtitleDelivery.BurnedIn] subtitle, on a transcoded plan: send [PlaybackRepository.reportStop] for this plan,
 * then call [PlaybackRepository.prepare] again.
 */
data class PlaybackPlan(
    val itemId: String,
    val mediaSourceId: String,
    val playSessionId: String,
    val url: String,
    /** True when the server remuxes or transcodes; the URL is then an HLS playlist. */
    val isTranscoded: Boolean,
    val container: String?,
    val duration: Duration?,
    val audioTracks: List<AudioTrack>,
    val subtitleTracks: List<SubtitleTrack>,
    val audioIndex: Int?,
    val subtitleIndex: Int?,
    /** The file on the server, whatever the server sends to the player. */
    val source: SourceFacts,
)

/** The file on the server, for the statistics panel ("Original media") and the Quality menu. */
data class SourceFacts(
    val container: String?,
    /** Bytes. */
    val size: Long?,
    /** Bits per second, all streams together. */
    val bitrate: Int?,
    /** The first video stream. */
    val video: VideoFacts?,
)

data class VideoFacts(
    val codec: String?,
    /** For example "Main". */
    val profile: String?,
    /** As the server stores it: 41 for H.264 level 4.1, 120 for HEVC level 4. */
    val level: Double?,
    /** Bits per second. */
    val bitrate: Int?,
    /** Frames per second. */
    val frameRate: Float?,
    val bitDepth: Int?,
    /** For example "yuv420p". */
    val pixelFormat: String?,
    /** Null is SDR. */
    val hdr: HdrFormat?,
    /** For example "bt709". */
    val colorSpace: String?,
    val colorPrimaries: String?,
    val colorTransfer: String?,
)

data class Chapter(
    /** As the server has it; null when the file names none. */
    val name: String?,
    val start: Duration,
    /** Null when the server has no picture for it. */
    val image: Image?,
)

enum class SegmentKind { Intro, Recap, Preview, Credits, Ad }

data class MediaSegment(val kind: SegmentKind, val start: Duration, val end: Duration)

/**
 * Scrubbing preview pictures at one width. The server packs them in sheets of [columns] × [rows] pictures, row
 * by row; picture `i` shows the video at `i × interval`, for `i` in `0 until count`. Get one with [picture].
 */
data class Trickplay(
    /** Of one picture, in pixels. */
    val width: Int,
    val height: Int,
    val columns: Int,
    val rows: Int,
    val count: Int,
    val interval: Duration,
    /** One URL per sheet, in order. They carry the access token: never log them. */
    val sheetUrls: List<String>,
)

/** Picture [index] of [Trickplay]: crop the rectangle ([x], [y], [Trickplay.width], [Trickplay.height]) of [url]. */
data class TrickplayPicture(val url: String, val x: Int, val y: Int)

fun Trickplay.picture(index: Int): TrickplayPicture {
    require(index in 0 until count) { "picture $index of $count" }
    val perSheet = columns * rows
    val place = index % perSheet
    return TrickplayPicture(sheetUrls[index / perSheet], x = place % columns * width, y = place / columns * height)
}

/** What the player shows about an item besides the stream and the neighbouring episodes. */
data class PlayerItem(
    /** Header titles: [Item.name], [Item.seriesName], [Item.seasonNumber], [Item.episodeNumber], [Item.year]. */
    val item: Item,
    /** Sorted by start. */
    val chapters: List<Chapter>,
    /** One per width the server made, narrowest first. Empty when the server has none. */
    val trickplay: List<Trickplay>,
    /**
     * Sorted by start. Empty is the usual case: the server only has segments when a plugin made them. Also empty
     * when the segments request fails, since they are not needed to play.
     */
    val segments: List<MediaSegment>,
)

/**
 * The episodes before and after one episode in the server's episode order of the show, across seasons (specials
 * included where the server places them). Null at either end.
 */
data class Neighbours(val previous: Episode?, val next: Episode?)

interface PlaybackRepository {
    /**
     * Preview pictures are those of the item's own file, which [prepare] plays (server 12.4 puts it first). The
     * item and its segments are asked at the same time; a failed segments request gives no segments, except
     * [DataError.Unauthorized], which fails the call. Playback can start once this and [prepare] succeed;
     * [neighbours] is loaded beside them.
     */
    suspend fun playerItem(itemId: String): Outcome<PlayerItem>

    /**
     * For Previous, Next and the "Up next" card. A film or an item without a show gives no neighbours, without a
     * request. A failure means the neighbours are unknown, not that there are none: playback goes on.
     */
    suspend fun neighbours(item: Item): Outcome<Neighbours>

    /**
     * [subtitleIndex] null means no subtitles. Null [audioIndex] lets the server choose. On direct play the
     * player seeks to [start] itself; see [PlaybackPlan]. A lower [PlayerCapabilities.maxBitrate] than
     * [SourceFacts.bitrate] gives a transcode whose video bitrate is that limit minus the audio bitrate.
     */
    suspend fun prepare(
        itemId: String,
        start: Duration,
        audioIndex: Int?,
        subtitleIndex: Int?,
        capabilities: PlayerCapabilities,
    ): Outcome<PlaybackPlan>

    suspend fun reportStart(plan: PlaybackPlan, position: Duration, paused: Boolean): Outcome<Unit>

    /**
     * Report while playing and also while paused: each report keeps a transcode alive, and the server stops a
     * transcode after 60 s without one (TranscodeManager, server 12.4).
     */
    suspend fun reportProgress(plan: PlaybackPlan, position: Duration, paused: Boolean): Outcome<Unit>

    suspend fun reportStop(plan: PlaybackPlan, position: Duration): Outcome<Unit>
}
