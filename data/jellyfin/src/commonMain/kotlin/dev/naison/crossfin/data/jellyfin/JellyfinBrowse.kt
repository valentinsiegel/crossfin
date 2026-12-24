package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.FeaturedTitle
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageType
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.LetterStart
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.LibraryRepository
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Page
import dev.naison.crossfin.core.SearchKind
import dev.naison.crossfin.core.SearchRepository
import dev.naison.crossfin.core.WatchState
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import java.time.LocalDateTime
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.jellyfin.sdk.api.client.extensions.imageApi
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.personApi
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.api.client.extensions.userViewApi
import org.jellyfin.sdk.model.UUID
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemDtoQueryResult
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ImageType as SdkImageType
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.MediaType
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.serializer.toUUID

/** How many recently played episodes give the shows' last play dates in continueWatching(). */
private const val RECENTLY_PLAYED_WINDOW = 100

/**
 * The server's next episodes: per show the next not watched one and, for a rewatch, the next
 * watched one after the most recently played (server 12.4 TVSeriesManager). In progress episodes
 * are left out. [keepDays]: only the shows played in the last days, as jellyfin-androidtv's
 * homeNextUpMaxDays; null: every show.
 */
internal suspend fun Connection.Signed.nextUp(
    seriesId: UUID?,
    fields: List<ItemFields>,
    keepDays: Int? = null,
) =
    api.showApi
        .getNextUp(
            userId = userId,
            seriesId = seriesId,
            fields = fields,
            enableUserData = true,
            nextUpDateCutoff = keepDays?.let { LocalDateTime.now().minusDays(it.toLong()) },
            enableTotalRecordCount = false,
            enableResumable = false,
            enableRewatching = true,
        )
        .content
        .items

/** Episodes sorted by the date the user last played them, most recent first. */
internal suspend fun Connection.Signed.recentlyPlayedEpisodes(
    parentId: UUID?,
    limit: Int,
): List<Item> =
    api.libraryApi
        .getItems(
            userId = userId,
            parentId = parentId,
            recursive = true,
            includeItemTypes = listOf(BaseItemKind.EPISODE),
            sortBy = listOf(ItemSortBy.DATE_PLAYED),
            sortOrder = listOf(SortOrder.DESCENDING),
            limit = limit,
            enableUserData = true,
            enableImages = false,
            enableTotalRecordCount = false,
        )
        .content
        .items
        .map { it.toItem() }

/** The show's episodes in the server's order, starting at the episode [from] when given. */
internal suspend fun Connection.Signed.episodesInOrder(
    seriesId: UUID,
    fields: List<ItemFields>,
    season: Int? = null,
    from: UUID? = null,
    limit: Int = 1,
) =
    api.showApi
        .getEpisodes(
            seriesId = seriesId,
            userId = userId,
            season = season,
            startItemId = from,
            limit = limit,
            fields = fields,
            enableUserData = true,
        )
        .content
        .items

/** The library's film or show with the most recent release date (premiere date). */
internal suspend fun Connection.Signed.newestRelease(library: Library): BaseItemDto? =
    api.libraryApi
        .getItems(
            userId = userId,
            parentId = library.id.toUUID(),
            recursive = true,
            includeItemTypes =
                when (library.kind) {
                    LibraryKind.Movies -> listOf(BaseItemKind.MOVIE)
                    LibraryKind.Shows -> listOf(BaseItemKind.SERIES)
                    LibraryKind.Mixed -> libraryItemTypes
                },
            sortBy = listOf(ItemSortBy.PREMIERE_DATE),
            sortOrder = listOf(SortOrder.DESCENDING),
            limit = 1,
            fields = listOf(ItemFields.OVERVIEW, ItemFields.GENRES),
            enableUserData = true,
            enableTotalRecordCount = false,
        )
        .content
        .items
        .firstOrNull()

internal fun BaseItemDtoQueryResult.toPage() =
    Page(items.map { it.toItem() }, startIndex, totalRecordCount)

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinHome(private val connection: Connection) : HomeRepository {
    override suspend fun libraries(): Outcome<List<Library>> = connection.withUser {
        api.userViewApi.getUserViews(userId = userId).content.items.mapNotNull { view ->
            val kind =
                when (view.collectionType) {
                    CollectionType.MOVIES -> LibraryKind.Movies
                    CollectionType.TVSHOWS -> LibraryKind.Shows
                    null -> LibraryKind.Mixed
                    else -> return@mapNotNull null
                }
            Library(id = view.id.toString(), name = view.name.orEmpty(), kind = kind)
        }
    }

    // The three lists, and the requests for shows they do not settle, are needed for a correct row:
    // any failure
    // fails it.
    override suspend fun continueWatching(keepDays: Int?): Outcome<List<Item>> =
        connection.withUser {
            coroutineScope {
                val resume = async {
                    api.libraryApi
                        .getResumeItems(
                            userId = userId,
                            mediaTypes = listOf(MediaType.VIDEO),
                            includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.EPISODE),
                            enableUserData = true,
                        )
                        .content
                        .items
                        .map { it.toItem() }
                }
                val nextUp = async {
                    nextUp(seriesId = null, fields = emptyList(), keepDays = keepDays).map {
                        it.toItem()
                    }
                }
                val played = async {
                    recentlyPlayedEpisodes(parentId = null, limit = RECENTLY_PLAYED_WINDOW)
                }
                continueWatching(
                    resume.await(),
                    nextUp.await(),
                    played.await(),
                    lastPlayed = { show ->
                        recentlyPlayedEpisodes(parentId = show.toUUID(), limit = 1).firstOrNull()
                    },
                    episodesFrom = { show, episode, limit ->
                        episodesInOrder(
                                show.toUUID(),
                                fields = emptyList(),
                                from = episode.toUUID(),
                                limit = limit,
                            )
                            .map { it.toItem() }
                    },
                )
            }
        }

    override suspend fun featured(libraries: List<Library>): Outcome<List<FeaturedTitle>> =
        connection.withUser {
            val slides = coroutineScope {
                libraries
                    .map { library ->
                        async { runCatchingRequest { newestRelease(library)?.toFeaturedTitle() } }
                    }
                    .awaitAll()
            }
            // A failed library gives no slide; only when every library failed does the carousel
            // fail.
            if (slides.isNotEmpty() && slides.all { it.isFailure })
                throw slides.first().exceptionOrNull()!!
            slides.mapNotNull { it.getOrNull() }
        }

    override suspend fun latest(libraryId: String, hideWatched: Boolean): Outcome<List<Item>> =
        connection.withUser {
            val latest =
                api.libraryApi
                    .getLatestMedia(
                        userId = userId,
                        parentId = libraryId.toUUID(),
                        isPlayed = false.takeIf { hideWatched },
                        enableUserData = true,
                    )
                    .content
                    .map { dto ->
                        // The row shows posters; an episode's own primary image is a still.
                        val item = dto.toItem()
                        if (dto.type == BaseItemKind.EPISODE)
                            item.copy(primaryImage = dto.seriesPoster() ?: item.primaryImage)
                        else item
                    }
            val showIds =
                latest
                    .filter { it.kind == ItemKind.Episode || it.kind == ItemKind.Season }
                    .mapNotNull { it.seriesId }
                    .distinct()
            // Secondary: without it the entries keep their own watch state.
            val shows =
                if (showIds.isEmpty()) emptyMap()
                else
                    secondary(emptyMap()) {
                        api.libraryApi
                            .getItems(
                                userId = userId,
                                ids = showIds.map { it.toUUID() },
                                enableUserData = true,
                                enableImages = false,
                                enableTotalRecordCount = false,
                            )
                            .content
                            .items
                            .associate { it.id.toString() to it.userData.toWatchState() }
                    }
            withShowWatch(latest, shows)
        }
}

/**
 * Episode and Season entries drawn as their show take the show's watch state ([shows] by show id).
 */
internal fun withShowWatch(latest: List<Item>, shows: Map<String, WatchState>): List<Item> =
    latest.map { item ->
        val show = shows[item.seriesId]
        if ((item.kind == ItemKind.Episode || item.kind == ItemKind.Season) && show != null)
            item.copy(watch = show)
        else item
    }

internal val libraryItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES)

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinLibrary(private val connection: Connection) : LibraryRepository {
    override suspend fun items(
        libraryId: String,
        startIndex: Int,
        limit: Int,
    ): Outcome<Page<Item>> = connection.withUser {
        api.libraryApi
            .getItems(
                userId = userId,
                parentId = libraryId.toUUID(),
                recursive = true,
                includeItemTypes = libraryItemTypes,
                sortBy = listOf(ItemSortBy.SORT_NAME),
                sortOrder = listOf(SortOrder.ASCENDING),
                startIndex = startIndex,
                limit = limit,
                enableUserData = true,
                enableTotalRecordCount = true,
            )
            .content
            .toPage()
    }

    // One call with sort names only: on a 623-title library 0.3 MB in about 0.3 s, against about
    // 1.9 s for 26
    // count calls 4 at a time (measured on server 12.4).
    override suspend fun letterStarts(libraryId: String): Outcome<List<LetterStart>> =
        connection.withUser {
            letterStarts(
                api.libraryApi
                    .getItems(
                        userId = userId,
                        parentId = libraryId.toUUID(),
                        recursive = true,
                        includeItemTypes = libraryItemTypes,
                        fields = listOf(ItemFields.SORT_NAME),
                        enableImages = false,
                        enableUserData = false,
                        enableTotalRecordCount = false,
                    )
                    .content
                    .items
                    .map { it.sortName ?: it.name.orEmpty() },
            )
        }

    override suspend fun indexOfLetter(libraryId: String, letter: Char): Outcome<Int> {
        if (letter == '#') return Outcome.Success(0)
        if (letter !in 'A'..'Z') return Outcome.Failure(DataError.Unexpected)
        return connection.withUser {
            // Number of items whose sort name is before the letter = index of the first item at
            // that letter.
            api.libraryApi
                .getItems(
                    userId = userId,
                    parentId = libraryId.toUUID(),
                    recursive = true,
                    includeItemTypes = libraryItemTypes,
                    nameLessThan = letter.toString(),
                    limit = 0,
                    enableTotalRecordCount = true,
                )
                .content
                .totalRecordCount
        }
    }
}

/**
 * Letter starts as the server computes indexOfLetter: the index of a letter is the number of titles
 * whose sort name, lower-cased in ASCII only (SQLite lower()), is less than the letter (12.4
 * nameLessThan filter). '#' starts at 0 and holds what sorts before "a"; anything after "z" falls
 * under Z, as in the grid.
 */
internal fun letterStarts(sortNames: List<String>): List<LetterStart> {
    val keys = sortNames.map { name ->
        buildString { name.forEach { append(if (it in 'A'..'Z') it + ('a' - 'A') else it) } }
    }
    val starts =
        listOf('#' to 0) +
            ('A'..'Z').map { letter -> letter to keys.count { it < letter.lowercase() } }
    return starts.mapIndexed { i, (letter, index) ->
        val next = starts.getOrNull(i + 1)?.second ?: sortNames.size
        LetterStart(letter, index, hasTitles = next > index)
    }
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinSearch(private val connection: Connection) : SearchRepository {
    override suspend fun search(text: String, kind: SearchKind, limit: Int): Outcome<Page<Item>> =
        connection.withUser {
            val result =
                if (kind == SearchKind.People) {
                    api.personApi
                        .getPersons(searchTerm = text, limit = limit, userId = userId)
                        .content
                } else {
                    val type =
                        when (kind) {
                            SearchKind.Movies -> BaseItemKind.MOVIE
                            SearchKind.Shows -> BaseItemKind.SERIES
                            else -> BaseItemKind.EPISODE
                        }
                    api.libraryApi
                        .getItems(
                            userId = userId,
                            searchTerm = text,
                            includeItemTypes = listOf(type),
                            recursive = true,
                            limit = limit,
                            enableUserData = true,
                            enableTotalRecordCount = true,
                        )
                        .content
                }
            result.toPage()
        }
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinImages(private val connection: Connection) : ImageUrls {
    // Item image GET endpoints carry no [Authorize] attribute on server 12.4 (ImageController), so
    // the URL
    // holds no token. No format is forced: a resized transparent original (PNG, WebP, GIF) comes
    // back as WebP when
    // the request accepts it, else as PNG, so a logo keeps its transparency
    // (ImageProcessor.GetOutputFormat).
    override fun url(image: Image, maxWidth: Int, maxHeight: Int): String? {
        val api = connection.current.value?.api ?: return null
        return runCatching {
            api.imageApi.getItemImageUrl(
                itemId = image.itemId.toUUID(),
                imageType =
                    when (image.type) {
                        ImageType.Primary -> SdkImageType.PRIMARY
                        ImageType.Backdrop -> SdkImageType.BACKDROP
                        ImageType.Thumb -> SdkImageType.THUMB
                        ImageType.Logo -> SdkImageType.LOGO
                        ImageType.Chapter -> SdkImageType.CHAPTER
                    },
                maxWidth = maxWidth,
                maxHeight = maxHeight,
                tag = image.tag,
                imageIndex = image.index.takeIf { image.type == ImageType.Chapter || it > 0 },
            )
        }
            .getOrNull()
    }
}
