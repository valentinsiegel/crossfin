package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Secret
import kotlin.time.Instant
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

// The JSON the app sends to the server and reads from it. The classes have the names of the
// server's API description, with the fields the app writes or reads only. A field that an answer
// must hold has no default value and is not nullable, as in the Jellyfin SDK the app used before
// (1.9.4): an answer without it is not read. A field with one of a list of values (item type,
// stream type...) is a String: a value the app does not know fails nothing.

/**
 * The server writes every field name with a capital first letter. Otherwise as the SDK's
 * ApiSerializer: fields the app does not know are skipped, and a null field is not written.
 */
@OptIn(ExperimentalSerializationApi::class)
internal val JSON = Json {
    ignoreUnknownKeys = true
    allowSpecialFloatingPointValues = true
    explicitNulls = false
    coerceInputValues = true
    encodeDefaults = true
    namingStrategy = JsonNamingStrategy { _, _, name -> name.replaceFirstChar { it.uppercase() } }
}

private val ID = Regex("([0-9a-f]{8})-?([0-9a-f]{4})-?([0-9a-f]{4})-?([0-9a-f]{4})-?([0-9a-f]{12})")

/**
 * This id as the app keeps it, in `:core` and in what it saves: lower case with dashes, the form
 * the SDK gave. The server writes ids as 32 hex digits and reads both forms. Null: not an id.
 */
internal fun String.toIdOrNull(): String? =
    ID.matchEntire(lowercase())?.destructured?.let { (a, b, c, d, e) -> "$a-$b-$c-$d-$e" }

/** As [toIdOrNull]; what is not an id fails the call. */
internal fun String.toId(): String = toIdOrNull() ?: unusable("not an id")

/** An id of an answer, read with [toIdOrNull]. */
internal typealias Id = @Serializable(with = IdSerializer::class) String

internal object IdSerializer : KSerializer<String> {
    override val descriptor = PrimitiveSerialDescriptor("Id", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): String =
        decoder.decodeString().toIdOrNull() ?: throw SerializationException("not an id")

    override fun serialize(encoder: Encoder, value: String) = encoder.encodeString(value)
}

/**
 * A date of an answer. The server's dates are UTC. Null for a text that is not a date with its
 * offset, and for 0001-01-01, which the server writes for "no date".
 */
internal fun String.toInstantOrNull(): Instant? =
    if (startsWith("0001-01-01")) null else Instant.parseOrNull(this)

/** The server's names of the item types the app knows (BaseItemKind). */
internal object ItemType {
    const val FILM = "Movie"
    const val SHOW = "Series"
    const val SEASON = "Season"
    const val EPISODE = "Episode"
    const val PERSON = "Person"
}

/** The server's names of the stream types the app knows (MediaStreamType). */
internal object StreamType {
    const val VIDEO = "Video"
    const val AUDIO = "Audio"
    const val SUBTITLE = "Subtitle"
}

/** The server's names of the roles the app knows (PersonKind). */
internal object PersonType {
    const val ACTOR = "Actor"
    const val GUEST_STAR = "GuestStar"
    const val DIRECTOR = "Director"
    const val WRITER = "Writer"
    const val PRODUCER = "Producer"
    const val COMPOSER = "Composer"
}

/** How the server delivers a subtitle track (SubtitleDeliveryMethod). */
internal object SubtitleMethod {
    const val EMBED = "Embed"
    const val EXTERNAL = "External"
    const val HLS = "Hls"
}

/**
 * The server's video range types, under its names and in the order of the SDK, which is the order
 * the device profile lists them in.
 */
internal enum class VideoRangeType {
    Unknown,
    SDR,
    HDR10,
    HLG,
    DOVI,
    DOVIWithHDR10,
    DOVIWithHLG,
    DOVIWithSDR,
    DOVIWithEL,
    DOVIWithHDR10Plus,
    DOVIWithELHDR10Plus,
    DOVIInvalid,
    HDR10Plus,
}

@Serializable
internal class PublicSystemInfo(
    val serverName: String?,
    val version: String?,
    val productName: String?,
    val id: String?,
)

/** The answer of the server to the search on the local network. */
@Serializable
internal class ServerDiscoveryInfo(val address: String, val id: String, val name: String)

@Serializable
internal class UserDto(val id: Id, val name: String?, val configuration: UserConfiguration?)

/**
 * Sent back whole to change one of its fields: every field of server 12.4, as the SDK. A field that
 * is missing in the answer is left out.
 */
@Serializable
internal data class UserConfiguration(
    val audioLanguagePreference: String?,
    val playDefaultAudioTrack: Boolean?,
    val subtitleLanguagePreference: String?,
    val displayMissingEpisodes: Boolean?,
    val groupedFolders: List<Id>?,
    val subtitleMode: String?,
    val displayCollectionsView: Boolean?,
    val enableLocalPassword: Boolean?,
    val orderedViews: List<Id>?,
    val latestItemsExcludes: List<Id>?,
    val myMediaExcludes: List<Id>?,
    @SerialName("HidePlayedInLatest") val hideWatchedInLatest: Boolean?,
    val rememberAudioSelections: Boolean?,
    val rememberSubtitleSelections: Boolean?,
    val enableNextEpisodeAutoPlay: Boolean?,
    val castReceiverId: String?,
)

@Serializable internal class AuthenticateUserByName(val username: String, val pw: Secret)

@Serializable internal class QuickConnectDto(val secret: Secret)

@Serializable internal class AuthenticationResult(val user: UserDto?, val accessToken: Secret?)

@Serializable
internal class QuickConnectResult(val authenticated: Boolean, val secret: Secret, val code: String)

@Serializable
internal class BaseItemDtoQueryResult(
    val items: List<BaseItemDto>,
    val totalRecordCount: Int,
    val startIndex: Int,
)

@Serializable
internal class QueryFiltersLegacy(
    val genres: List<String> = emptyList(),
    val years: List<Int> = emptyList(),
)

@Serializable
internal class BaseItemDto(
    val id: Id,
    val type: String,
    val name: String?,
    val sortName: String?,
    val overview: String?,
    val genres: List<String>?,
    val status: String?,
    val officialRating: String?,
    val productionYear: Int?,
    val premiereDate: String?,
    val endDate: String?,
    /** When the server added the item; only with the field "DateCreated". */
    val dateCreated: String?,
    val productionLocations: List<String>?,
    val runTimeTicks: Long?,
    val indexNumber: Int?,
    val parentIndexNumber: Int?,
    @SerialName("SeriesId") val showId: Id?,
    @SerialName("SeriesName") val showName: String?,
    val seasonId: Id?,
    /** How many items a folder holds for the user; only with the field "ChildCount". */
    val childCount: Int?,
    val collectionType: String?,
    val userData: UserItemDataDto?,
    /** By image type: "Primary", "Logo", "Thumb". */
    val imageTags: Map<String, String>?,
    val backdropImageTags: List<String>?,
    @SerialName("SeriesPrimaryImageTag") val showPrimaryImageTag: String?,
    val parentThumbItemId: Id?,
    val parentThumbImageTag: String?,
    val parentBackdropItemId: Id?,
    val parentBackdropImageTags: List<String>?,
    val people: List<BaseItemPerson>?,
    val mediaSources: List<MediaSourceInfo>?,
    val mediaStreams: List<MediaStream>?,
    val chapters: List<ChapterInfo>?,
    /** By media source id, then by width. */
    val trickplay: Map<String, Map<String, TrickplayInfoDto>?>?,
)

@Serializable
internal class UserItemDataDto(
    val playbackPositionTicks: Long,
    @SerialName("Played") val watched: Boolean,
    @SerialName("UnplayedItemCount") val unwatchedCount: Int?,
    val lastPlayedDate: String?,
)

@Serializable
internal class BaseItemPerson(
    val id: Id,
    val name: String?,
    val role: String?,
    val type: String = "Unknown",
    val primaryImageTag: String?,
)

@Serializable
internal data class MediaSourceInfo(
    val id: String?,
    val container: String?,
    val size: Long?,
    val bitrate: Int?,
    val eTag: String?,
    val runTimeTicks: Long?,
    val supportsDirectPlay: Boolean,
    val supportsDirectStream: Boolean,
    val transcodingUrl: String?,
    val transcodingContainer: String?,
    val mediaStreams: List<MediaStream>?,
    val defaultAudioStreamIndex: Int?,
    val defaultSubtitleStreamIndex: Int?,
)

@Serializable
internal class MediaStream(
    val type: String,
    val index: Int,
    val codec: String?,
    val language: String?,
    val title: String?,
    val displayTitle: String?,
    val profile: String?,
    val isDefault: Boolean,
    val isForced: Boolean,
    val isExternal: Boolean,
    val isTextSubtitleStream: Boolean,
    val channelLayout: String?,
    val channels: Int?,
    val bitRate: Int?,
    val sampleRate: Int?,
    val width: Int?,
    val height: Int?,
    val videoRangeType: String = VideoRangeType.Unknown.name,
    val level: Double?,
    val referenceFrameRate: Float?,
    val bitDepth: Int?,
    val pixelFormat: String?,
    val colorSpace: String?,
    val colorPrimaries: String?,
    val colorTransfer: String?,
    val deliveryMethod: String?,
    val deliveryUrl: String?,
    val isExternalUrl: Boolean?,
)

@Serializable
internal class ChapterInfo(val startPositionTicks: Long, val name: String?, val imageTag: String?)

@Serializable
internal class TrickplayInfoDto(
    val width: Int,
    val height: Int,
    val tileWidth: Int,
    val tileHeight: Int,
    val thumbnailCount: Int,
    val interval: Int,
)

@Serializable internal class MediaSegmentDtoQueryResult(val items: List<MediaSegmentDto>)

@Serializable
internal class MediaSegmentDto(
    val type: String = "Unknown",
    val startTicks: Long,
    val endTicks: Long,
)

@Serializable
internal class ImageInfo(
    val imageType: String,
    val imageIndex: Int?,
    val imageTag: String?,
    val width: Int?,
    val height: Int?,
)

@Serializable internal class ParentalRating(val value: Int?)

@Serializable
internal class PlaybackInfoDto(
    val userId: String,
    val maxStreamingBitrate: Int,
    val startTimeTicks: Long,
    val audioStreamIndex: Int?,
    val subtitleStreamIndex: Int,
    val maxAudioChannels: Int,
    val deviceProfile: DeviceProfile,
    val enableDirectPlay: Boolean,
    val enableDirectStream: Boolean,
    val enableTranscoding: Boolean,
    val allowVideoStreamCopy: Boolean,
    val allowAudioStreamCopy: Boolean,
    val alwaysBurnInSubtitleWhenTranscoding: Boolean,
)

@Serializable
internal class PlaybackInfoResponse(
    val mediaSources: List<MediaSourceInfo>,
    val playSessionId: String?,
    val errorCode: String?,
)

@Serializable
internal class DeviceProfile(
    val name: String,
    val maxStreamingBitrate: Int,
    val maxStaticBitrate: Int,
    val directPlayProfiles: List<DirectPlayProfile>,
    val transcodingProfiles: List<TranscodingProfile>,
    /** Not used; the SDK wrote the empty list. */
    val containerProfiles: List<String> = emptyList(),
    val codecProfiles: List<CodecProfile>,
    val subtitleProfiles: List<SubtitleProfile>,
)

@Serializable
internal class DirectPlayProfile(
    val container: String,
    val audioCodec: String,
    val videoCodec: String,
    val type: String,
)

@Serializable
internal class TranscodingProfile(
    val container: String,
    val type: String,
    val videoCodec: String,
    val audioCodec: String,
    val protocol: String,
    val conditions: List<ProfileCondition> = emptyList(),
)

@Serializable
internal class CodecProfile(
    val type: String,
    val conditions: List<ProfileCondition>,
    val applyConditions: List<ProfileCondition> = emptyList(),
    val codec: String? = null,
)

@Serializable
internal class ProfileCondition(
    val condition: String,
    val property: String,
    val value: String,
    val isRequired: Boolean = false,
)

@Serializable internal class SubtitleProfile(val format: String, val method: String)

/** The body of the reports of a playback's start and of its progress. */
@Serializable
internal class PlaybackProgressInfo(
    val canSeek: Boolean = true,
    val itemId: String,
    val mediaSourceId: String,
    val audioStreamIndex: Int?,
    val subtitleStreamIndex: Int,
    val isPaused: Boolean,
    val isMuted: Boolean = false,
    val positionTicks: Long,
    val playMethod: String,
    val playSessionId: String,
    val repeatMode: String = "RepeatNone",
    val playbackOrder: String = "Default",
)

@Serializable
internal class PlaybackStopInfo(
    val itemId: String,
    val mediaSourceId: String,
    val positionTicks: Long,
    val playSessionId: String,
    val failed: Boolean,
)

@Serializable
internal class SessionInfoDto(
    val playState: PlayerStateInfo?,
    val transcodingInfo: TranscodingInfo?,
)

@Serializable internal class PlayerStateInfo(val mediaSourceId: String?)

@Serializable
internal class TranscodingInfo(
    val audioCodec: String?,
    val videoCodec: String?,
    val isVideoDirect: Boolean,
    val isAudioDirect: Boolean,
    val bitrate: Int?,
    val framerate: Float?,
    val completionPercentage: Double?,
    val audioChannels: Int?,
    val transcodeReasons: List<String>,
)

/** A message of the server's WebSocket: its type only. */
@Serializable internal class SocketMessage(val messageType: String)

/** "ForceKeepAlive": the seconds after which the server closes a WebSocket that sent nothing. */
@Serializable internal class ForceKeepAlive(val data: Int)
