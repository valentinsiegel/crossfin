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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.microseconds
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.format
import kotlinx.datetime.format.char
import kotlinx.datetime.format.optional
import kotlinx.datetime.number
import kotlinx.datetime.offsetIn
import kotlinx.datetime.toLocalDateTime

/** Jellyfin counts time in ticks of 100 ns. */
internal fun Long.ticksToDuration(): Duration = (this / 10).microseconds

internal fun Duration.toTicks(): Long = inWholeMicroseconds * 10

// The server's dates are UTC: so are the day and the year read from them.
internal fun Instant.toDate(): Date =
    toLocalDateTime(TimeZone.UTC).let { Date(it.year, it.month.number, it.day) }

internal fun Instant.utcYear(): Int = toLocalDateTime(TimeZone.UTC).year

private val OFFSET_DATE_TIME = LocalDateTime.Format {
    date(LocalDate.Formats.ISO)
    char('T')
    hour()
    char(':')
    minute()
    char(':')
    second()
    optional {
        char('.')
        secondFraction(1, 9)
    }
}

/**
 * A date of a query, written as the Jellyfin SDK wrote it (1.9.4): the time in the device's zone,
 * then its offset from UTC, as in 2026-12-29T23:00:00.12+01:00.
 */
internal fun offsetDateTime(
    instant: Instant,
    zone: TimeZone = TimeZoneContext.System.currentTimeZone(),
): String = instant.toLocalDateTime(zone).format(OFFSET_DATE_TIME) + instant.offsetIn(zone)

internal fun String.toItemKind(): ItemKind =
    when (this) {
        ItemType.FILM -> ItemKind.Film
        ItemType.SHOW -> ItemKind.Show
        ItemType.SEASON -> ItemKind.Season
        ItemType.EPISODE -> ItemKind.Episode
        ItemType.PERSON -> ItemKind.Person
        else -> ItemKind.Other
    }

internal fun UserItemDataDto?.toWatchState(): WatchState =
    WatchState(
        watched = this?.watched ?: false,
        position = (this?.playbackPositionTicks ?: 0).ticksToDuration(),
        unwatchedCount = this?.unwatchedCount,
        lastPlayed = this?.lastPlayedDate?.toInstantOrNull(),
    )

/** The server's name of an image type. */
internal fun ImageType.serverName(): String =
    when (this) {
        ImageType.Primary -> "Primary"
        ImageType.Backdrop -> "Backdrop"
        ImageType.Thumb -> "Thumb"
        ImageType.Logo -> "Logo"
        ImageType.Chapter -> "Chapter"
    }

private fun BaseItemDto.ownImage(type: ImageType): Image? =
    imageTags?.get(type.serverName())?.let { Image(id, type, it) }

internal fun BaseItemDto.primaryImage(): Image? = ownImage(ImageType.Primary)

/** The item's own logo only: films and shows are the only titles drawn as a logo. */
internal fun BaseItemDto.logoImage(): Image? = ownImage(ImageType.Logo)

internal fun BaseItemDto.showPoster(): Image? = showId?.let { id ->
    showPrimaryImageTag?.let { Image(id, ImageType.Primary, it) }
}

internal fun BaseItemDto.thumbImage(): Image? =
    ownImage(ImageType.Thumb)
        ?: parentThumbItemId?.let { id ->
            parentThumbImageTag?.let { Image(id, ImageType.Thumb, it) }
        }

internal fun BaseItemDto.backdropImage(): Image? =
    backdropImageTags?.firstOrNull()?.let { Image(id, ImageType.Backdrop, it) }
        ?: parentBackdropItemId?.let { id ->
            parentBackdropImageTags?.firstOrNull()?.let { Image(id, ImageType.Backdrop, it) }
        }

internal fun BaseItemDto.toItem(): Item =
    Item(
        id = id,
        kind = type.toItemKind(),
        name = name.orEmpty(),
        year = productionYear,
        runtime = runTimeTicks?.ticksToDuration(),
        showId = showId,
        showName = showName,
        seasonNumber =
            if (type == ItemType.EPISODE) parentIndexNumber
            else if (type == ItemType.SEASON) indexNumber else null,
        episodeNumber = if (type == ItemType.EPISODE) indexNumber else null,
        watch = userData.toWatchState(),
        primaryImage = primaryImage() ?: showPoster().takeIf { type == ItemType.SEASON },
        thumbImage = thumbImage(),
        backdropImage = backdropImage(),
        logo = logoImage(),
        officialRating = officialRating,
        endYear = endDate?.toInstantOrNull()?.utcYear(),
        seasonId = seasonId,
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
        id = id,
        name = name.orEmpty(),
        number = indexNumber,
        watch = userData.toWatchState(),
    )

internal fun BaseItemDto.toEpisode(): Episode =
    Episode(
        id = id,
        name = name.orEmpty(),
        seasonId = seasonId,
        seasonNumber = parentIndexNumber,
        number = indexNumber,
        runtime = runTimeTicks?.ticksToDuration(),
        overview = overview,
        watch = userData.toWatchState(),
        image = primaryImage(),
        guestStars = guestStars(),
    )

/** [this]: a role of [PersonType], as the server writes it. */
internal fun String.toCreditType(): CreditType =
    when (this) {
        PersonType.ACTOR -> CreditType.Actor
        PersonType.GUEST_STAR -> CreditType.GuestStar
        PersonType.DIRECTOR -> CreditType.Director
        PersonType.WRITER -> CreditType.Writer
        PersonType.PRODUCER -> CreditType.Producer
        PersonType.COMPOSER -> CreditType.Composer
        else -> CreditType.Other
    }

private val BaseItemPerson.hasCharacter
    get() = type == PersonType.ACTOR || type == PersonType.GUEST_STAR

internal fun BaseItemPerson.toCredit(): Credit =
    Credit(
        personId = id,
        name = name.orEmpty(),
        character = role?.takeIf { hasCharacter && it.isNotBlank() },
        type = type.toCreditType(),
        image = primaryImageTag?.let { Image(id, ImageType.Primary, it) },
    )

internal fun BaseItemDto.guestStars(): List<Credit> =
    people.orEmpty().filter { it.type == PersonType.GUEST_STAR }.map { it.toCredit() }

internal fun BaseItemDto.cast(): List<Credit> =
    people.orEmpty().filter { it.type == PersonType.ACTOR }.map { it.toCredit() }

/** [this]: a name of [VideoRangeType], as the server writes it. */
internal fun String.toHdrFormat(): HdrFormat? =
    when (this) {
        VideoRangeType.HDR10.name -> HdrFormat.Hdr10
        VideoRangeType.HDR10Plus.name -> HdrFormat.Hdr10Plus
        VideoRangeType.HLG.name -> HdrFormat.Hlg
        VideoRangeType.DOVI.name,
        VideoRangeType.DOVIWithHDR10.name,
        VideoRangeType.DOVIWithHLG.name,
        VideoRangeType.DOVIWithSDR.name,
        VideoRangeType.DOVIWithEL.name,
        VideoRangeType.DOVIWithHDR10Plus.name,
        VideoRangeType.DOVIWithELHDR10Plus.name -> HdrFormat.DolbyVision
        else -> null
    }

internal fun List<MediaStream>.toMediaFacts(defaultAudioIndex: Int?): MediaFacts? {
    val video = firstOrNull { it.type == StreamType.VIDEO }
    val audios = filter { it.type == StreamType.AUDIO }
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
    val video = mediaStreams.orEmpty().firstOrNull { it.type == StreamType.VIDEO }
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
            "Intro" -> SegmentKind.Intro
            "Recap" -> SegmentKind.Recap
            "Preview" -> SegmentKind.Preview
            "Outro" -> SegmentKind.Credits
            "Commercial" -> SegmentKind.Ad
            else -> return null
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
