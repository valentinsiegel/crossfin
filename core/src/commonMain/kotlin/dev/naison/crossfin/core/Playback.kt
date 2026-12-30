package dev.naison.crossfin.core

import kotlin.time.Duration

/**
 * What the player can play, filled by the player from the device's decoders. Codec and container
 * names are Jellyfin's, in lower case: "h264", "hevc", "av1", "aac", "eac3", "mkv", "mp4", "srt"...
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
    /**
     * Text formats the player loads from a separate file. The server converts other text formats to
     * one of these.
     */
    val externalSubtitleFormats: Set<String>,
    /** Formats the player reads inside the video file during direct play, such as "pgssub". */
    val embeddedSubtitleFormats: Set<String>,
    /**
     * What the decoders report per video codec, keyed like [videoCodecs] ("h264", "hevc", "av1"). A
     * codec left out is limited by [maxWidth] and [maxHeight] only, as before.
     */
    val videoDecoders: Map<String, VideoDecoder> = emptyMap(),
    /**
     * Dolby Vision profile 7 (dual layer, range types DOVI_WITH_EL and DOVI_WITH_ELHDR10_PLUS):
     * only read when [hdrFormats] has [HdrFormat.DolbyVision]. Profiles 5 and 8 need
     * [HdrFormat.DolbyVision] only.
     */
    val dolbyVisionProfile7: Boolean = true,
    /**
     * The video formats of the TV's hardware decoders alone, for "Software decoding" off; null: the
     * same as with the software decoders.
     */
    val hardwareVideo: VideoCapabilities? = null,
    /**
     * The container of the parts of the HLS stream the server makes when it remuxes or transcodes:
     * "ts" (MPEG-TS) or "mp4".
     */
    val hlsContainer: String = "ts",
)

/** The video part of [PlayerCapabilities], as there. */
data class VideoCapabilities(
    val videoCodecs: Set<String>,
    val hdrFormats: Set<HdrFormat>,
    val maxWidth: Int,
    val maxHeight: Int,
    val videoDecoders: Map<String, VideoDecoder>,
    val dolbyVisionProfile7: Boolean,
)

/**
 * One video codec's decoders, in the server's units. Profile names are the server's (any case):
 * "high", "main", "baseline", "constrained baseline", "high 10" for H.264; "main", "main 10" for
 * HEVC; "main" for AV1.
 */
data class VideoDecoder(
    /** Profiles it plays; others are transcoded. Empty: no profile limit. */
    val profiles: Set<String>,
    /** Highest level per profile: H.264 level × 10 (41 is 4.1), HEVC level × 30 (153 is 5.1). */
    val maxLevels: Map<String, Int>,
    val maxWidth: Int,
    val maxHeight: Int,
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

    /**
     * Needs the server to draw it into the video: call [PlaybackRepository.prepare] again with its
     * index.
     */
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
    /** A picture format (PGS, VobSub, DVB): the player cannot move it in time. */
    val image: Boolean = false,
    /**
     * A text track inside the video file as a separate SRT file, which the server extracts on
     * request (SubtitleController, 12.4) without a new play session; null for other tracks.
     */
    val fileUrl: String? = null,
)

/**
 * What to play. Direct play ([isTranscoded] false): [url] is the file itself. Transcoded: [url] is
 * an HLS playlist of the whole item from 0 (server 12.4 adds StartTimeTicks only to non-HLS URLs,
 * StreamInfo.ToUrl). In both cases the player seeks to the start position itself. [url] holds no
 * access token: the player sends [authorization] as the Authorization header of every request for
 * it, the parts of a playlist included. To change the audio track, or to show a
 * [SubtitleDelivery.BurnedIn] subtitle, on a transcoded plan: send [PlaybackRepository.reportStop]
 * for this plan, then call [PlaybackRepository.prepare] again.
 */
data class PlaybackPlan(
    val itemId: String,
    val mediaSourceId: String,
    val playSessionId: String,
    val url: String,
    val authorization: Secret,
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
    /**
     * The tracks the server itself would start this item with for this user; null when it could not
     * be read.
     */
    val serverChoice: TrackChoice? = null,
    val method: PlayMethod = if (isTranscoded) PlayMethod.Transcode else PlayMethod.DirectPlay,
    /**
     * Why the server would not direct play, as PlaybackInfo predicted it: the TranscodeReasons of
     * its URL. Empty on direct play and when the URL has none. [PlaybackRepository.transcodeReport]
     * tells what the server actually does.
     */
    val reasons: List<TranscodeReason> = emptyList(),
)

/**
 * How the server sends the item, as PlaybackInfo predicts it. The playback reports name any plan
 * that is not direct play a transcode, as jellyfin-web does for what plays the transcoding URL.
 */
enum class PlayMethod {
    /** The file itself. */
    DirectPlay,

    /**
     * Remux: the server only changes the container, streams are copied. [PlaybackPlan.isTranscoded]
     * is true.
     */
    DirectStream,

    /** The server re-encodes video or audio (or both). */
    Transcode,
}

/** Why the server remuxes or transcodes, with the server's names (TranscodeReason, server 12.4). */
enum class TranscodeReason {
    ContainerNotSupported,
    VideoCodecNotSupported,
    AudioCodecNotSupported,
    SubtitleCodecNotSupported,
    AudioIsExternal,
    SecondaryAudioNotSupported,
    VideoProfileNotSupported,
    VideoLevelNotSupported,
    VideoResolutionNotSupported,
    VideoBitDepthNotSupported,
    VideoFramerateNotSupported,
    RefFramesNotSupported,
    AnamorphicVideoNotSupported,
    InterlacedVideoNotSupported,
    AudioChannelsNotSupported,
    AudioProfileNotSupported,
    AudioSampleRateNotSupported,
    AudioBitDepthNotSupported,
    ContainerBitrateExceedsLimit,
    VideoBitrateNotSupported,
    AudioBitrateNotSupported,
    UnknownVideoStreamInfo,
    UnknownAudioStreamInfo,
    DirectPlayError,
    VideoRangeTypeNotSupported,
    VideoCodecTagNotSupported,
    StreamCountExceedsLimit,
    VideoRotationNotSupported,
}

/**
 * What the server does for a play session, as it reports it (its TranscodingInfo). Codecs are those
 * it sends, in lower case; [videoDirect] and [audioDirect]: copied, not re-encoded.
 */
data class TranscodeReport(
    val videoCodec: String?,
    val audioCodec: String?,
    val videoDirect: Boolean,
    val audioDirect: Boolean,
    val reasons: List<TranscodeReason>,
    /** Bits per second, all streams it sends. */
    val bitrate: Int? = null,
    val audioChannels: Int? = null,
    /** Part of the item converted so far, 0 to 100. */
    val progress: Double? = null,
    /** Frames per second the server converts at. */
    val frameRate: Float? = null,
)

/**
 * The server's pick (MediaSourceManager.SetDefaultAudioAndSubtitleStreamIndices, 12.4): the track
 * last chosen for this item when the user's "remember audio/subtitle selections" is on, else by the
 * user's audio language, "play default audio track", subtitle language and subtitle mode set on the
 * server. Null [subtitleIndex] is no subtitles.
 */
data class TrackChoice(val audioIndex: Int?, val subtitleIndex: Int?)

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
    /**
     * Frames per second: the server's reference rate (MediaStream.ReferenceFrameRate, 12.4), the
     * average rate, or the real rate when the average is missing or reads 1000 or more.
     * jellyfin-web divides the transcode speed by it.
     */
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

enum class SegmentKind {
    Intro,
    Recap,
    Preview,
    Credits,
    Ad,
}

data class MediaSegment(val kind: SegmentKind, val start: Duration, val end: Duration)

/**
 * Scrubbing preview pictures at one width. The server packs them in sheets of [columns] × [rows]
 * pictures, row by row; picture `i` shows the video at `i × interval`, for `i` in `0 until count`.
 * Get one with [image].
 */
data class Trickplay(
    /** Of one picture, in pixels. */
    val width: Int,
    val height: Int,
    val columns: Int,
    val rows: Int,
    val count: Int,
    val interval: Duration,
    /** One URL per sheet, in order, without access token. */
    val sheetUrls: List<String>,
    /** The Authorization header to send with the request of a sheet. */
    val authorization: Secret,
)

/**
 * Picture [index] of [Trickplay]: crop the rectangle ([x], [y], [Trickplay.width],
 * [Trickplay.height]) of [url].
 */
data class TrickplayImage(val url: String, val x: Int, val y: Int)

fun Trickplay.image(index: Int): TrickplayImage {
    require(index in 0 until count) { "picture $index of $count" }
    val perSheet = columns * rows
    val place = index % perSheet
    return TrickplayImage(
        sheetUrls[index / perSheet],
        x = place % columns * width,
        y = place / columns * height,
    )
}

/** What the player shows about an item besides the stream and the neighbouring episodes. */
data class PlayerItem(
    /**
     * Header titles: [Item.name], [Item.showName], [Item.seasonNumber], [Item.episodeNumber],
     * [Item.year].
     */
    val item: Item,
    /** Sorted by start. */
    val chapters: List<Chapter>,
    /** One per width the server made, narrowest first. Empty when the server has none. */
    val trickplay: List<Trickplay>,
    /**
     * Sorted by start. Empty is the usual case: the server only has segments when a plugin made
     * them. Also empty when the segments request fails, since they are not needed to play.
     */
    val segments: List<MediaSegment>,
    /** The guest stars of an episode. */
    val guests: List<Credit> = emptyList(),
    /**
     * The actors of the item itself: for the cast of an episode's show,
     * [PlaybackRepository.showCast].
     */
    val cast: List<Credit> = emptyList(),
)

/**
 * The episodes before and after one episode in the server's episode order of the show, across
 * seasons (specials included where the server places them). Null at either end.
 */
data class Neighbours(val previous: Episode?, val next: Episode?)

/**
 * What the server re-encodes in place of copying it, after the player failed on a stream:
 * [PlaybackRepository.prepare].
 */
enum class Conversion {
    /** The sound; the video is still copied when the player plays its format. */
    Sound,

    /** Video and sound. */
    All,
}

interface PlaybackRepository {
    /**
     * Preview pictures are those of the item's own file, which [prepare] plays (server 12.4 puts it
     * first). The item and its segments are asked at the same time; a failed segments request gives
     * no segments, except [DataError.Unauthorized], which fails the call. Playback can start once
     * this and [prepare] succeed; [neighbours] is loaded beside them.
     */
    suspend fun playerItem(itemId: String): Outcome<PlayerItem>

    /**
     * For Previous, Next and the "Up next" card. A film or an item without a show gives no
     * neighbours, without a request. A failure means the neighbours are unknown, not that there are
     * none: playback goes on.
     */
    suspend fun neighbours(item: Item): Outcome<Neighbours>

    /** The cast of the show of an episode, as on the show's page. */
    suspend fun showCast(showId: String): Outcome<List<Credit>>

    /**
     * [subtitleIndex] null means no subtitles. Null [audioIndex] lets the server choose. The player
     * seeks to [start] itself, on direct play and on transcodes; see [PlaybackPlan]. A lower
     * [PlayerCapabilities.maxBitrate] than [SourceFacts.bitrate] gives a transcode whose video
     * bitrate is that limit minus the audio bitrate. [convert]: for a stream the player failed on,
     * no direct play and no copy of what it names, which the server re-encodes to the formats and
     * bitrate of [capabilities].
     */
    suspend fun prepare(
        itemId: String,
        start: Duration,
        audioIndex: Int?,
        subtitleIndex: Int?,
        capabilities: PlayerCapabilities,
        convert: Conversion? = null,
    ): Outcome<PlaybackPlan>

    /**
     * What the server is doing for [plan], from its sessions of this device. Null when it has no
     * report for it: direct play, or the remux or transcode has not started yet.
     */
    suspend fun transcodeReport(plan: PlaybackPlan): Outcome<TranscodeReport?>

    suspend fun reportStart(plan: PlaybackPlan, position: Duration, paused: Boolean): Outcome<Unit>

    /**
     * Report while playing and also while paused: each report keeps a transcode alive, and the
     * server stops a transcode after 60 s without one (TranscodeManager, server 12.4).
     */
    suspend fun reportProgress(
        plan: PlaybackPlan,
        position: Duration,
        paused: Boolean,
    ): Outcome<Unit>

    suspend fun reportStop(plan: PlaybackPlan, position: Duration): Outcome<Unit>

    /**
     * [failed]: playback stopped on an error (player or stream error, not the user's Stop or Back).
     * The server then saves nothing from this report: the position stays the one of the last
     * [reportProgress], and the item is never marked played (SessionManager.OnPlaybackStopped,
     * 12.4). False is [reportStop] above.
     */
    suspend fun reportStop(plan: PlaybackPlan, position: Duration, failed: Boolean): Outcome<Unit> =
        reportStop(plan, position)

    /**
     * The separate subtitle file of [track], at [SubtitleTrack.url]. For a track inside the video
     * ([SubtitleTrack.fileUrl]) the server may take minutes the first time. A cancel closes the
     * connection.
     */
    suspend fun subtitleFile(track: SubtitleTrack): Outcome<ByteArray>
}
