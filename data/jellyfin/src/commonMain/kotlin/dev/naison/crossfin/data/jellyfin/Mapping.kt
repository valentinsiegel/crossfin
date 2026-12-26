package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Chapter
import dev.naison.crossfin.core.Credit
import dev.naison.crossfin.core.CreditType
import dev.naison.crossfin.core.Date
import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.FeaturedTitle
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageType
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.MediaFacts
import dev.naison.crossfin.core.MediaSegment
import dev.naison.crossfin.core.Season
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.SegmentKind
import dev.naison.crossfin.core.SourceFacts
import dev.naison.crossfin.core.Trickplay
import dev.naison.crossfin.core.VideoFacts
import dev.naison.crossfin.core.WatchState
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Duration
import kotlin.time.Duration.Companion.microseconds
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlin.time.toKotlinInstant
import org.jellyfin.sdk.model.DateTime
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.BaseItemPerson
import org.jellyfin.sdk.model.api.ChapterInfo
import org.jellyfin.sdk.model.api.ImageType as SdkImageType
import org.jellyfin.sdk.model.api.MediaSegmentDto
import org.jellyfin.sdk.model.api.MediaSegmentType
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PersonKind
import org.jellyfin.sdk.model.api.TrickplayInfoDto
import org.jellyfin.sdk.model.api.UserItemDataDto
import org.jellyfin.sdk.model.api.VideoRangeType

/** Jellyfin counts time in ticks of 100 ns. */
internal fun Long.ticksToDuration(): Duration = (this / 10).microseconds

internal fun Duration.toTicks(): Long = inWholeMicroseconds * 10

/** The SDK gives DateTime.MIN for dates it cannot read, such as the server's 0001-01-01. */
internal fun DateTime?.orNullIfMissing(): DateTime? = this?.takeIf { it != DateTime.MIN }

// The SDK turns server dates (UTC) into LocalDateTime in the device zone; go back to UTC.
private fun DateTime.toUtc() = atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneOffset.UTC)

internal fun DateTime.toInstant(): Instant =
    atZone(ZoneId.systemDefault()).toInstant().toKotlinInstant()

internal fun DateTime.toDate(): Date = toUtc().let { Date(it.year, it.monthValue, it.dayOfMonth) }

internal fun DateTime.utcYear(): Int = toUtc().year

internal fun BaseItemKind.toItemKind(): ItemKind =
    when (this) {
        BaseItemKind.MOVIE -> ItemKind.Film
        BaseItemKind.SERIES -> ItemKind.Show
        BaseItemKind.SEASON -> ItemKind.Season
        BaseItemKind.EPISODE -> ItemKind.Episode
        BaseItemKind.PERSON -> ItemKind.Person
        else -> ItemKind.Other
    }

internal fun UserItemDataDto?.toWatchState(): WatchState =
    WatchState(
        watched = this?.played ?: false,
        position = (this?.playbackPositionTicks ?: 0).ticksToDuration(),
        unwatchedCount = this?.unplayedItemCount,
        lastPlayed = this?.lastPlayedDate.orNullIfMissing()?.toInstant(),
    )

private fun BaseItemDto.ownImage(type: SdkImageType, coreType: ImageType): Image? =
    imageTags?.get(type)?.let { Image(id.toString(), coreType, it) }

internal fun BaseItemDto.primaryImage(): Image? = ownImage(SdkImageType.PRIMARY, ImageType.Primary)

/** The item's own logo only: films and shows are the only titles drawn as a logo. */
internal fun BaseItemDto.logoImage(): Image? = ownImage(SdkImageType.LOGO, ImageType.Logo)

internal fun BaseItemDto.showPoster(): Image? = seriesId?.let { id ->
    seriesPrimaryImageTag?.let { Image(id.toString(), ImageType.Primary, it) }
}

internal fun BaseItemDto.thumbImage(): Image? =
    ownImage(SdkImageType.THUMB, ImageType.Thumb)
        ?: parentThumbItemId?.let { id ->
            parentThumbImageTag?.let { Image(id.toString(), ImageType.Thumb, it) }
        }

internal fun BaseItemDto.backdropImage(): Image? =
    backdropImageTags?.firstOrNull()?.let { Image(id.toString(), ImageType.Backdrop, it) }
        ?: parentBackdropItemId?.let { id ->
            parentBackdropImageTags?.firstOrNull()?.let {
                Image(id.toString(), ImageType.Backdrop, it)
            }
        }

internal fun BaseItemDto.toItem(): Item =
    Item(
        id = id.toString(),
        kind = type.toItemKind(),
        name = name.orEmpty(),
        year = productionYear,
        runtime = runTimeTicks?.ticksToDuration(),
        showId = seriesId?.toString(),
        showName = seriesName,
        seasonNumber =
            if (type == BaseItemKind.EPISODE) parentIndexNumber
            else if (type == BaseItemKind.SEASON) indexNumber else null,
        episodeNumber = if (type == BaseItemKind.EPISODE) indexNumber else null,
        watch = userData.toWatchState(),
        primaryImage = primaryImage() ?: showPoster().takeIf { type == BaseItemKind.SEASON },
        thumbImage = thumbImage(),
        backdropImage = backdropImage(),
        logo = logoImage(),
        officialRating = officialRating,
        endYear = endDate.orNullIfMissing()?.utcYear(),
        seasonId = seasonId?.toString(),
    )

internal fun BaseItemDto.toFeaturedTitle(): FeaturedTitle =
    FeaturedTitle(
        toItem(),
        overview,
        genres.orEmpty(),
        logoImage(),
        running = status == "Continuing",
    )

internal fun BaseItemDto.toSeason(): Season =
    Season(
        id = id.toString(),
        name = name.orEmpty(),
        number = indexNumber,
        watch = userData.toWatchState(),
    )

internal fun BaseItemDto.toEpisode(): Episode =
    Episode(
        id = id.toString(),
        name = name.orEmpty(),
        seasonId = seasonId?.toString(),
        seasonNumber = parentIndexNumber,
        number = indexNumber,
        runtime = runTimeTicks?.ticksToDuration(),
        overview = overview,
        watch = userData.toWatchState(),
        image = primaryImage(),
        guestStars = guestStars(),
    )

internal fun PersonKind.toCreditType(): CreditType =
    when (this) {
        PersonKind.ACTOR -> CreditType.Actor
        PersonKind.GUEST_STAR -> CreditType.GuestStar
        PersonKind.DIRECTOR -> CreditType.Director
        PersonKind.WRITER -> CreditType.Writer
        PersonKind.PRODUCER -> CreditType.Producer
        PersonKind.COMPOSER -> CreditType.Composer
        else -> CreditType.Other
    }

private val PersonKind.hasCharacter
    get() = this == PersonKind.ACTOR || this == PersonKind.GUEST_STAR

internal fun BaseItemPerson.toCredit(): Credit =
    Credit(
        personId = id.toString(),
        name = name.orEmpty(),
        character = role?.takeIf { type.hasCharacter && it.isNotBlank() },
        type = type.toCreditType(),
        image = primaryImageTag?.let { Image(id.toString(), ImageType.Primary, it) },
    )

internal fun BaseItemDto.guestStars(): List<Credit> =
    people.orEmpty().filter { it.type == PersonKind.GUEST_STAR }.map { it.toCredit() }

internal fun BaseItemDto.cast(): List<Credit> =
    people.orEmpty().filter { it.type == PersonKind.ACTOR }.map { it.toCredit() }

internal fun VideoRangeType.toHdrFormat(): HdrFormat? =
    when (this) {
        VideoRangeType.HDR10 -> HdrFormat.Hdr10
        VideoRangeType.HDR10_PLUS -> HdrFormat.Hdr10Plus
        VideoRangeType.HLG -> HdrFormat.Hlg
        VideoRangeType.DOVI,
        VideoRangeType.DOVI_WITH_HDR10,
        VideoRangeType.DOVI_WITH_HLG,
        VideoRangeType.DOVI_WITH_SDR,
        VideoRangeType.DOVI_WITH_EL,
        VideoRangeType.DOVI_WITH_HDR10_PLUS,
        VideoRangeType.DOVI_WITH_ELHDR10_PLUS -> HdrFormat.DolbyVision
        else -> null
    }

internal fun List<MediaStream>.toMediaFacts(defaultAudioIndex: Int?): MediaFacts? {
    val video = firstOrNull { it.type == MediaStreamType.VIDEO }
    val audios = filter { it.type == MediaStreamType.AUDIO }
    val audio =
        audios.firstOrNull { it.index == defaultAudioIndex }
            ?: audios.firstOrNull { it.isDefault }
            ?: audios.firstOrNull()
    if (video == null && audio == null) return null
    return MediaFacts(
        width = video?.width,
        height = video?.height,
        hdr = video?.videoRangeType?.toHdrFormat(),
        audioCodec = audio?.codec,
        audioProfile = audio?.profile,
        audioChannelLayout = audio?.channelLayout,
    )
}

internal fun MediaSourceInfo.toSourceFacts(): SourceFacts {
    val video = mediaStreams.orEmpty().firstOrNull { it.type == MediaStreamType.VIDEO }
    return SourceFacts(
        container = container,
        size = size,
        bitrate = bitrate,
        video =
            video?.let {
                VideoFacts(
                    codec = it.codec,
                    profile = it.profile,
                    level = it.level,
                    bitrate = it.bitRate,
                    frameRate = it.referenceFrameRate,
                    bitDepth = it.bitDepth,
                    pixelFormat = it.pixelFormat,
                    hdr = it.videoRangeType.toHdrFormat(),
                    colorSpace = it.colorSpace,
                    colorPrimaries = it.colorPrimaries,
                    colorTransfer = it.colorTransfer,
                )
            },
    )
}

/**
 * [index] is the chapter's position in the server's list, which is also its picture index
 * (ChapterRepository).
 */
internal fun ChapterInfo.toChapter(itemId: String, index: Int): Chapter =
    Chapter(
        name = name,
        start = startPositionTicks.ticksToDuration(),
        image = imageTag?.let { Image(itemId, ImageType.Chapter, it, index) },
    )

/** Unknown segments have no Skip button and no colour: left out. */
internal fun MediaSegmentDto.toMediaSegment(): MediaSegment? {
    val kind =
        when (type) {
            MediaSegmentType.INTRO -> SegmentKind.Intro
            MediaSegmentType.RECAP -> SegmentKind.Recap
            MediaSegmentType.PREVIEW -> SegmentKind.Preview
            MediaSegmentType.OUTRO -> SegmentKind.Credits
            MediaSegmentType.COMMERCIAL -> SegmentKind.Ad
            MediaSegmentType.UNKNOWN -> return null
        }
    return MediaSegment(kind, startTicks.ticksToDuration(), endTicks.ticksToDuration())
}

/** [sheetUrl] gives the URL of a sheet from its index. */
internal fun TrickplayInfoDto.toTrickplay(
    authorization: Secret,
    sheetUrl: (Int) -> String,
): Trickplay {
    val perSheet = tileWidth * tileHeight
    val sheets = (thumbnailCount + perSheet - 1) / perSheet
    return Trickplay(
        width = width,
        height = height,
        columns = tileWidth,
        rows = tileHeight,
        count = thumbnailCount,
        interval = interval.milliseconds,
        sheetUrls = List(sheets) { sheetUrl(it) },
        authorization = authorization,
    )
}

/**
 * The entries before and after the current one, in this list's order; none when the current one is
 * absent.
 */
internal fun <T> List<T>.around(isCurrent: (T) -> Boolean): Pair<T?, T?> {
    val at = indexOfFirst(isCurrent)
    if (at < 0) return null to null
    return getOrNull(at - 1) to getOrNull(at + 1)
}
