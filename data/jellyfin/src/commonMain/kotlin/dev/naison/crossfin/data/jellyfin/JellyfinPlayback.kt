package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.AudioTrack
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.PlaybackRepository
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.SubtitleTrack
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.mediaInfoApi
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.api.client.extensions.videoApi
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PlayMethod
import org.jellyfin.sdk.model.api.PlaybackErrorCode
import org.jellyfin.sdk.model.api.PlaybackInfoDto
import org.jellyfin.sdk.model.api.PlaybackOrder
import org.jellyfin.sdk.model.api.PlaybackProgressInfo
import org.jellyfin.sdk.model.api.PlaybackStartInfo
import org.jellyfin.sdk.model.api.PlaybackStopInfo
import org.jellyfin.sdk.model.api.RepeatMode
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.jellyfin.sdk.model.serializer.toUUID
import kotlin.time.Duration

/** Jellyfin's subtitle index for "no subtitles". */
private const val NO_SUBTITLES = -1

internal class JellyfinPlayback(private val connection: Connection) : PlaybackRepository {
    override suspend fun prepare(
        itemId: String,
        start: Duration,
        audioIndex: Int?,
        subtitleIndex: Int?,
        capabilities: PlayerCapabilities,
    ): Outcome<PlaybackPlan> {
        val result = connection.withUser {
            val info = api.mediaInfoApi.getPostedPlaybackInfo(
                itemId = itemId.toUUID(),
                data = PlaybackInfoDto(
                    userId = userId,
                    maxStreamingBitrate = capabilities.maxBitrate,
                    startTimeTicks = start.toTicks(),
                    audioStreamIndex = audioIndex,
                    subtitleStreamIndex = subtitleIndex ?: NO_SUBTITLES,
                    maxAudioChannels = capabilities.maxAudioChannels,
                    deviceProfile = capabilities.toDeviceProfile(),
                    enableDirectPlay = true,
                    enableDirectStream = true,
                    enableTranscoding = true,
                    alwaysBurnInSubtitleWhenTranscoding = false,
                ),
            ).content
            when (info.errorCode) {
                null -> Unit
                PlaybackErrorCode.NOT_ALLOWED -> return@withUser Outcome.Failure(DataError.Forbidden)
                else -> return@withUser Outcome.Failure(DataError.Unexpected)
            }
            val source = info.mediaSources.firstOrNull()
                ?: return@withUser Outcome.Failure(DataError.Unexpected)
            val transcodingUrl = source.transcodingUrl
            val url = when {
                source.supportsDirectPlay -> api.videoApi.getVideoStreamUrl(
                    itemId = itemId.toUUID(),
                    container = source.container,
                    static = true,
                    mediaSourceId = source.id,
                    playSessionId = info.playSessionId,
                    tag = source.eTag,
                ) + "&${ApiClient.QUERY_ACCESS_TOKEN}=${account.token}"
                // Remux or transcode; the server puts the token in this URL.
                transcodingUrl != null -> api.createUrl(transcodingUrl, ignorePathParameters = true)
                else -> return@withUser Outcome.Failure(DataError.Unexpected)
            }
            val streams = source.mediaStreams.orEmpty()
            Outcome.Success(
                PlaybackPlan(
                    itemId = itemId,
                    mediaSourceId = checkNotNull(source.id),
                    playSessionId = checkNotNull(info.playSessionId),
                    url = url,
                    isTranscoded = !source.supportsDirectPlay,
                    container = if (source.supportsDirectPlay) source.container else source.transcodingContainer,
                    duration = source.runTimeTicks?.ticksToDuration(),
                    audioTracks = streams.filter { it.type == MediaStreamType.AUDIO }.map { it.toAudioTrack() },
                    subtitleTracks = streams.filter { it.type == MediaStreamType.SUBTITLE }.map { it.toSubtitleTrack(api) },
                    audioIndex = audioIndex ?: source.defaultAudioStreamIndex,
                    subtitleIndex = subtitleIndex,
                ),
            )
        }
        return when (result) {
            is Outcome.Success -> result.value
            is Outcome.Failure -> result
        }
    }

    override suspend fun reportStart(plan: PlaybackPlan, position: Duration, paused: Boolean) = connection.withUser {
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
        Unit
    }

    override suspend fun reportProgress(plan: PlaybackPlan, position: Duration, paused: Boolean) = connection.withUser {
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
        Unit
    }

    override suspend fun reportStop(plan: PlaybackPlan, position: Duration) = connection.withUser {
        api.sessionApi.reportPlaybackStopped(
            PlaybackStopInfo(
                itemId = plan.itemId.toUUID(),
                mediaSourceId = plan.mediaSourceId,
                positionTicks = position.toTicks(),
                playSessionId = plan.playSessionId,
                failed = false,
            ),
        )
        Unit
    }

    override suspend fun ping(plan: PlaybackPlan) = connection.withUser {
        api.sessionApi.pingPlaybackSession(plan.playSessionId)
        Unit
    }

    private val PlaybackPlan.playMethod get() = if (isTranscoded) PlayMethod.TRANSCODE else PlayMethod.DIRECT_PLAY
}

internal fun MediaStream.toAudioTrack() = AudioTrack(
    index = index,
    language = language,
    title = title,
    codec = codec,
    profile = profile,
    channelLayout = channelLayout,
    isDefault = isDefault,
    serverLabel = displayTitle,
)

internal fun MediaStream.toSubtitleTrack(api: ApiClient): SubtitleTrack {
    val delivery = when (deliveryMethod) {
        SubtitleDeliveryMethod.EXTERNAL -> SubtitleDelivery.External
        SubtitleDeliveryMethod.EMBED, SubtitleDeliveryMethod.HLS -> SubtitleDelivery.Embedded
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
        url = path?.let { if (isExternalUrl == true) it else api.createUrl(it, ignorePathParameters = true) },
        // DeliveryUrl ends with "Stream.<format>".
        urlFormat = path?.substringBefore('?')?.substringAfterLast('.', "")?.ifEmpty { null },
        serverLabel = displayTitle,
    )
}
