package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.AudioTrack
import dev.naison.crossfin.core.Conversion
import dev.naison.crossfin.core.Credit
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.MediaSegment
import dev.naison.crossfin.core.Neighbours
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlayMethod
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.PlaybackRepository
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.PlayerItem
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.SubtitleTrack
import dev.naison.crossfin.core.TrackChoice
import dev.naison.crossfin.core.TranscodeReason
import dev.naison.crossfin.core.TranscodeReport
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.time.Duration
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.mediaInfoApi
import org.jellyfin.sdk.api.client.extensions.mediaSegmentApi
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.api.client.extensions.subtitleApi
import org.jellyfin.sdk.api.client.extensions.videoApi
import org.jellyfin.sdk.model.UUID
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PlayMethod as SdkPlayMethod
import org.jellyfin.sdk.model.api.PlaybackErrorCode
import org.jellyfin.sdk.model.api.PlaybackInfoDto
import org.jellyfin.sdk.model.api.PlaybackOrder
import org.jellyfin.sdk.model.api.PlaybackProgressInfo
import org.jellyfin.sdk.model.api.PlaybackStartInfo
import org.jellyfin.sdk.model.api.PlaybackStopInfo
import org.jellyfin.sdk.model.api.RepeatMode
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.jellyfin.sdk.model.serializer.toUUID
import org.jellyfin.sdk.model.serializer.toUUIDOrNull

/** Jellyfin's subtitle index for "no subtitles". */
private const val NO_SUBTITLES = -1

/** The timeouts of Media3's DefaultHttpDataSource, which reads the video. */
private const val TIMEOUT_MS = 8_000

/**
 * The server answers a subtitle file of a track in the video once it has read that track out of the
 * whole file (SubtitleEncoder, 12.4), then keeps it: more than 2 minutes the first time for a film
 * on the test server, at once after.
 */
private const val SUBTITLE_READ_TIMEOUT_MS = 300_000

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinPlayback(
    private val connection: Connection,
    private val settings: SettingsRepository,
) : PlaybackRepository {
    override suspend fun playerItem(itemId: String): Outcome<PlayerItem> = connection.withUser {
        val id = itemId.toUUID()
        coroutineScope {
            val segments = async { segmentsOrNone(id) }
            // The full item: chapters and the trickplay manifest come with it (DtoOptions() has
            // every field, 12.4).
            val item = api.libraryApi.getItem(id, userId).content
            // The manifest is keyed by media source id; the item's own file has the item's id.
            val trickplay =
                item.trickplay
                    .orEmpty()
                    .entries
                    .firstOrNull { it.key.toUUIDOrNull() == id }
                    ?.value
                    .orEmpty()
            PlayerItem(
                item = item.toItem(),
                chapters =
                    item.chapters.orEmpty().mapIndexed { index, chapter ->
                        chapter.toChapter(item.id.toString(), index)
                    },
                trickplay =
                    trickplay.values
                        .sortedBy { it.width }
                        .map { info ->
                            // Tile sheets need authentication (TrickplayController,
                            // [Authorize]).
                            info.toTrickplay(authorization) { sheet ->
                                api.createUrl(
                                    "/Videos/{itemId}/Trickplay/{width}/{index}.jpg",
                                    mapOf("itemId" to id, "width" to info.width, "index" to sheet),
                                )
                            }
                        },
                segments = segments.await(),
                guests = item.guestStars(),
                cast = item.cast(),
            )
        }
    }

    private suspend fun Connection.Signed.segmentsOrNone(id: UUID): List<MediaSegment> =
        secondary(emptyList()) {
            api.mediaSegmentApi
                .getItemSegments(id)
                .content
                .items
                .mapNotNull { it.toMediaSegment() }
                .sortedBy { it.start }
        }

    override suspend fun neighbours(item: Item): Outcome<Neighbours> {
        val showId =
            item.showId?.takeIf { item.kind == ItemKind.Episode }
                ?: return Outcome.Success(Neighbours(null, null))
        return connection.withUser {
            val id = item.id.toUUID()
            val (previous, next) =
                api.showApi
                    .getEpisodes(
                        seriesId = showId.toUUID(),
                        userId = userId,
                        // The server returns the episode with the one before and after it, across
                        // seasons.
                        adjacentTo = id,
                        isMissing = false,
                        fields = EPISODE_FIELDS,
                        enableUserData = true,
                    )
                    .content
                    .items
                    .around { it.id == id }
            Neighbours(previous?.toEpisode(), next?.toEpisode())
        }
    }

    override suspend fun showCast(showId: String): Outcome<List<Credit>> = connection.withUser {
        api.libraryApi.getItem(showId.toUUID(), userId).content.cast()
    }

    override suspend fun prepare(
        itemId: String,
        start: Duration,
        audioIndex: Int?,
        subtitleIndex: Int?,
        capabilities: PlayerCapabilities,
        convert: Conversion?,
    ): Outcome<PlaybackPlan> {
        val hdr = settings.hdr.first()
        val advanced = settings.advanced.first()
        val device = capabilities.following(advanced, settings.audio.first())
        return connection.withUser {
            // A failure ends the scope, and with it the request of [sources].
            coroutineScope {
                // The server's own pick for this user is on the item's media sources; PlaybackInfo
                // replaces it with the indexes asked
                // (MediaInfoHelper.SetDeviceSpecificSubtitleInfo, 12.4).
                val sources = async {
                    secondary(null) {
                        api.libraryApi
                            .getItems(
                                userId = userId,
                                ids = listOf(itemId.toUUID()),
                                fields = listOf(ItemFields.MEDIA_SOURCES),
                                enableImages = false,
                                enableUserData = false,
                            )
                            .content
                            .items
                            .firstOrNull()
                            ?.mediaSources
                    }
                }
                val info =
                    api.mediaInfoApi
                        .getPostedPlaybackInfo(
                            itemId = itemId.toUUID(),
                            data =
                                PlaybackInfoDto(
                                    userId = userId,
                                    maxStreamingBitrate = device.maxBitrate,
                                    startTimeTicks = start.toTicks(),
                                    audioStreamIndex = audioIndex,
                                    subtitleStreamIndex = subtitleIndex ?: NO_SUBTITLES,
                                    maxAudioChannels = device.maxAudioChannels,
                                    deviceProfile = device.toDeviceProfile(hdr),
                                    // Turning off direct play and direct stream alone still gives a
                                    // stream that copies what the transcoding profile names: the
                                    // copy flags go into the transcoding URL (MediaInfoHelper,
                                    // 12.4), where the server reads them before copying a stream.
                                    enableDirectPlay = convert == null,
                                    enableDirectStream = convert == null,
                                    allowVideoStreamCopy = convert != Conversion.All,
                                    allowAudioStreamCopy = convert == null,
                                    enableTranscoding = true,
                                    // "Burn subtitles into the video", as jellyfin-androidtv's
                                    // subtitlesBurnDuringTranscode.
                                    alwaysBurnInSubtitleWhenTranscoding = advanced.burnSubtitles,
                                ),
                        )
                        .content
                when (info.errorCode) {
                    null -> Unit
                    // The refusal comes in a 200 answer: handled as a 403.
                    PlaybackErrorCode.NOT_ALLOWED -> throw InvalidStatusException(403)
                    else -> unusable("playback error ${info.errorCode}")
                }
                val source = info.mediaSources.firstOrNull() ?: unusable("no media source")
                val transcodingUrl = source.transcodingUrl
                val url =
                    when {
                        source.supportsDirectPlay ->
                            api.videoApi.getVideoStreamUrl(
                                itemId = itemId.toUUID(),
                                container = source.container,
                                static = true,
                                mediaSourceId = source.id,
                                playSessionId = info.playSessionId,
                                tag = source.eTag,
                            )
                        // Remux or transcode.
                        transcodingUrl != null ->
                            withoutToken(api.createUrl(transcodingUrl, ignorePathParameters = true))
                        else -> unusable("no stream URL")
                    }
                val streams = source.mediaStreams.orEmpty()
                PlaybackPlan(
                    itemId = itemId,
                    mediaSourceId = source.id ?: unusable("no media source id"),
                    playSessionId = info.playSessionId ?: unusable("no play session id"),
                    url = url,
                    authorization = authorization,
                    isTranscoded = !source.supportsDirectPlay,
                    container =
                        if (source.supportsDirectPlay) source.container
                        else source.transcodingContainer,
                    duration = source.runTimeTicks?.ticksToDuration(),
                    audioTracks =
                        streams
                            .filter { it.type == MediaStreamType.AUDIO }
                            .map { it.toAudioTrack() },
                    subtitleTracks =
                        streams
                            .filter { it.type == MediaStreamType.SUBTITLE }
                            .map { stream ->
                                stream.toSubtitleTrack(
                                    api,
                                    subtitleFile(itemId, source, stream),
                                )
                            },
                    audioIndex = audioIndex ?: source.defaultAudioStreamIndex,
                    subtitleIndex = subtitleIndex,
                    source = source.toSourceFacts(),
                    serverChoice =
                        sources.await()?.firstOrNull { it.id == source.id }?.toTrackChoice(),
                    method = source.playMethod(),
                    reasons =
                        transcodingUrl
                            ?.takeUnless { source.supportsDirectPlay }
                            ?.let(::urlReasons)
                            .orEmpty(),
                )
            }
        }
    }

    override suspend fun transcodeReport(plan: PlaybackPlan): Outcome<TranscodeReport?> =
        connection.withUser {
            // A user who is not an administrator reads its own sessions only
            // (SessionManager.GetSessions, 12.4).
            val session =
                api.sessionApi.getSessions(deviceId = api.deviceInfo.id).content.firstOrNull {
                    it.playState?.mediaSourceId == plan.mediaSourceId && it.transcodingInfo != null
                }
            session?.transcodingInfo?.let { info ->
                TranscodeReport(
                    videoCodec = info.videoCodec,
                    audioCodec = info.audioCodec,
                    videoDirect = info.isVideoDirect,
                    audioDirect = info.isAudioDirect,
                    reasons = info.transcodeReasons.mapNotNull { reasonOf(it.serialName) },
                    bitrate = info.bitrate,
                    audioChannels = info.audioChannels,
                    progress = info.completionPercentage,
                    frameRate = info.framerate,
                )
            }
        }

    override suspend fun reportStart(
        plan: PlaybackPlan,
        position: Duration,
        paused: Boolean,
    ): Outcome<Unit> = connection.withUser {
        api.sessionApi.reportPlaybackStart(
            PlaybackStartInfo(
                canSeek = true,
                itemId = plan.itemId.toUUID(),
                mediaSourceId = plan.mediaSourceId,
                audioStreamIndex = plan.audioIndex,
                subtitleStreamIndex = plan.subtitleIndex ?: NO_SUBTITLES,
                isPaused = paused,
                isMuted = false,
                positionTicks = position.toTicks(),
                playMethod = plan.playMethod,
                playSessionId = plan.playSessionId,
                repeatMode = RepeatMode.REPEAT_NONE,
                playbackOrder = PlaybackOrder.DEFAULT,
            ),
        )
    }

    override suspend fun reportProgress(
        plan: PlaybackPlan,
        position: Duration,
        paused: Boolean,
    ): Outcome<Unit> = connection.withUser {
        api.sessionApi.reportPlaybackProgress(
            PlaybackProgressInfo(
                canSeek = true,
                itemId = plan.itemId.toUUID(),
                mediaSourceId = plan.mediaSourceId,
                audioStreamIndex = plan.audioIndex,
                subtitleStreamIndex = plan.subtitleIndex ?: NO_SUBTITLES,
                isPaused = paused,
                isMuted = false,
                positionTicks = position.toTicks(),
                playMethod = plan.playMethod,
                playSessionId = plan.playSessionId,
                repeatMode = RepeatMode.REPEAT_NONE,
                playbackOrder = PlaybackOrder.DEFAULT,
            ),
        )
    }

    override suspend fun reportStop(plan: PlaybackPlan, position: Duration): Outcome<Unit> =
        reportStop(plan, position, failed = false)

    override suspend fun reportStop(
        plan: PlaybackPlan,
        position: Duration,
        failed: Boolean,
    ): Outcome<Unit> = connection.withUser {
        api.sessionApi.reportPlaybackStopped(
            PlaybackStopInfo(
                itemId = plan.itemId.toUUID(),
                mediaSourceId = plan.mediaSourceId,
                positionTicks = position.toTicks(),
                playSessionId = plan.playSessionId,
                failed = failed,
            ),
        )
    }

    override suspend fun subtitleFile(track: SubtitleTrack): Outcome<ByteArray> {
        val url = track.url ?: return Outcome.Failure(DataError.NotFound)
        // The server's file of a track in the video takes long the first time; a file of its own
        // answers at once.
        val readTimeout = if (url == track.fileUrl) SUBTITLE_READ_TIMEOUT_MS else TIMEOUT_MS
        return connection.withUser {
            coroutineScope {
                val file =
                    URL(url).openConnection() as? HttpURLConnection ?: throw IOException("not HTTP")
                // A subtitle of the server can also be at an address of another host
                // (MediaStream.IsExternalUrl), which must not get the token.
                if (url.startsWith(api.createUrl("/")))
                    file.setRequestProperty("Authorization", authorization.reveal())
                file.connectTimeout = TIMEOUT_MS
                file.readTimeout = readTimeout
                val read = async { file.inputStream.use { it.readBytes() } }
                try {
                    read.await()
                } finally {
                    // A cancel closes the connection: a blocked read does not see a cancel by
                    // itself.
                    file.disconnect()
                }
            }
        }
    }

    /**
     * A text track inside the file as a separate SRT file: the server extracts and converts it on
     * request, from the item's file, so it fits direct play and transcodes alike, whose stream
     * starts at 0 (SubtitleController and SubtitleEncoder.GetSubtitles, 12.4).
     */
    private fun Connection.Signed.subtitleFile(
        itemId: String,
        source: MediaSourceInfo,
        stream: MediaStream,
    ): String? {
        if (stream.isExternal || !stream.isTextSubtitleStream) return null
        val sourceId = source.id ?: return null
        return api.subtitleApi.getSubtitleUrl(itemId.toUUID(), sourceId, stream.index, "srt")
    }

    /**
     * As jellyfin-web's playbackmanager.js: whatever plays the transcoding URL is reported as
     * Transcode (its DirectStream is the static file URL, which this app never plays). Any other
     * method makes the server drop the session's TranscodingInfo (SessionManager.OnPlaybackStart
     * and OnPlaybackProgress, 12.4), which [transcodeReport] reads.
     */
    private val PlaybackPlan.playMethod
        get() = if (isTranscoded) SdkPlayMethod.TRANSCODE else SdkPlayMethod.DIRECT_PLAY
}

internal fun MediaStream.toAudioTrack(): AudioTrack =
    AudioTrack(
        index = index,
        language = language,
        title = title,
        codec = codec,
        profile = profile,
        channelLayout = channelLayout,
        isDefault = isDefault,
        serverLabel = displayTitle,
        channels = channels,
        bitrate = bitRate,
        sampleRate = sampleRate,
    )

/**
 * As jellyfin-androidtv's PlaybackManager: SupportsDirectStream is only true when the server's own
 * pick was direct play or a remux, and then the transcoding URL copies the streams
 * (MediaInfoHelper, 12.4).
 */
internal fun MediaSourceInfo.playMethod(): PlayMethod =
    when {
        supportsDirectPlay -> PlayMethod.DirectPlay
        supportsDirectStream -> PlayMethod.DirectStream
        else -> PlayMethod.Transcode
    }

/** The server's reason names, as TranscodeReason has them. */
internal fun reasonOf(name: String): TranscodeReason? =
    TranscodeReason.entries.firstOrNull { it.name == name }

/**
 * The TranscodeReasons parameter of a transcoding URL: names joined with commas (StreamInfo.ToUrl,
 * 12.4).
 */
internal fun urlReasons(url: String): List<TranscodeReason> =
    url.substringAfter("TranscodeReasons=", "").substringBefore('&').split(',').mapNotNull {
        reasonOf(it.trim())
    }

private val ACCESS_PARAMETER = Regex("([?&])(?:ApiKey|api_key)=[^&]*&?", RegexOption.IGNORE_CASE)

/**
 * [url] without the access token that the server writes in the URLs it builds (StreamInfo.ToUrl,
 * 12.4): the token is sent in the Authorization header, so that no URL of the app holds it.
 */
internal fun withoutToken(url: String): String =
    url.replace(ACCESS_PARAMETER, "$1").trimEnd('?', '&')

/** Jellyfin's -1 is "no subtitles". */
internal fun MediaSourceInfo.toTrackChoice(): TrackChoice =
    TrackChoice(defaultAudioStreamIndex, defaultSubtitleStreamIndex?.takeIf { it != NO_SUBTITLES })

/** [fileUrl]: [SubtitleTrack.fileUrl]. */
internal fun MediaStream.toSubtitleTrack(api: ApiClient, fileUrl: String? = null): SubtitleTrack {
    val delivery =
        when (deliveryMethod) {
            SubtitleDeliveryMethod.EXTERNAL -> SubtitleDelivery.External
            SubtitleDeliveryMethod.EMBED,
            SubtitleDeliveryMethod.HLS -> SubtitleDelivery.Embedded
            else -> SubtitleDelivery.BurnedIn
        }
    val path = deliveryUrl?.takeIf { delivery == SubtitleDelivery.External }
    return SubtitleTrack(
        index = index,
        language = language,
        title = title,
        codec = codec,
        isDefault = isDefault,
        isForced = isForced,
        isExternalFile = isExternal,
        delivery = delivery,
        url =
            path?.let {
                if (isExternalUrl == true) it
                else withoutToken(api.createUrl(it, ignorePathParameters = true))
            },
        // DeliveryUrl ends with "Stream.<format>".
        urlFormat = path?.substringBefore('?')?.substringAfterLast('.', "")?.ifEmpty { null },
        serverLabel = displayTitle,
        image = !isTextSubtitleStream,
        fileUrl = fileUrl,
    )
}
