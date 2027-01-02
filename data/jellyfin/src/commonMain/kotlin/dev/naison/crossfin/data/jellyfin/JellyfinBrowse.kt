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
import dev.naison.crossfin.core.LibraryFilters
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.LibraryRepository
import dev.naison.crossfin.core.LibrarySort
import dev.naison.crossfin.core.LibraryView
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Page
import dev.naison.crossfin.core.SearchKind
import dev.naison.crossfin.core.SearchRepository
import dev.naison.crossfin.core.WatchState
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlin.time.Clock
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.minus

internal val LIBRARY_ITEM_TYPES: List<String> = listOf(ItemType.FILM, ItemType.SHOW)

/** How many recently played episodes give the shows' last play dates in continueWatching(). */
private const val RECENTLY_PLAYED_WINDOW = 100

/**
 * The server's next episodes: per show the next not watched one and, for a rewatch, the next
 * watched one after the most recently played (server 12.4 TVSeriesManager). In progress episodes
 * are left out. [keepDays]: only the shows played in the last days, as jellyfin-androidtv's
 * homeNextUpMaxDays; null: every show.
 */
internal suspend fun Connection.Signed.nextUp(
    showId: String?,
    fields: List<String>,
    keepDays: Int? = null,
): List<BaseItemDto> {
    // The same time of day, that many days ago on the device's calendar.
    val zone = TimeZoneContext.System.currentTimeZone()
    val cutoff = keepDays?.let { Clock.System.now().minus(it, DateTimeUnit.DAY, zone) }
    return api.nextUp(userId, fields, showId, cutoff?.let { offsetDateTime(it, zone) }).items
}

/** Episodes sorted by the date the user last played them, most recent first. */
internal suspend fun Connection.Signed.recentlyPlayedEpisodes(
    parentId: String?,
    limit: Int,
): List<Item> =
    api.items(
            userId = userId,
            parentId = parentId,
            recursive = true,
            includeItemTypes = listOf(ItemType.EPISODE),
            sortBy = listOf("DatePlayed"),
            sortOrder = listOf("Descending"),
            limit = limit,
            enableUserData = true,
            enableImages = false,
            enableTotalRecordCount = false,
        )
        .items
        .map { it.toItem() }

/** The show's episodes in the server's order, starting at the episode [from] when given. */
internal suspend fun Connection.Signed.episodesInOrder(
    showId: String,
    fields: List<String>,
    season: Int? = null,
    from: String? = null,
    limit: Int = 1,
): List<BaseItemDto> =
    api.episodes(
            showId = showId,
            userId = userId,
            season = season,
            startItemId = from,
            limit = limit,
            fields = fields,
            enableUserData = true,
        )
        .items

/** The library's film or show with the most recent release date (premiere date). */
internal suspend fun Connection.Signed.newestRelease(library: Library): BaseItemDto? =
    api.items(
            userId = userId,
            parentId = library.id.toId(),
            recursive = true,
            includeItemTypes =
                when (library.kind) {
                    LibraryKind.Films -> listOf(ItemType.FILM)
                    LibraryKind.Shows -> listOf(ItemType.SHOW)
                    LibraryKind.Mixed -> LIBRARY_ITEM_TYPES
                },
            sortBy = listOf("PremiereDate"),
            sortOrder = listOf("Descending"),
            limit = 1,
            fields = listOf("Overview", "Genres"),
            enableUserData = true,
            enableTotalRecordCount = false,
        )
        .items
        .firstOrNull()

internal fun BaseItemDtoQueryResult.toPage(): Page<Item> =
    Page(items.map { it.toItem() }, startIndex, totalRecordCount)

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinHome(private val connection: Connection) : HomeRepository {
    override suspend fun libraries(): Outcome<List<Library>> = connection.withUser {
        api.userViews(userId).items.mapNotNull { view ->
            val kind =
                when (view.collectionType) {
                    "movies" -> LibraryKind.Films
                    "tvshows" -> LibraryKind.Shows
                    null -> LibraryKind.Mixed
                    else -> return@mapNotNull null
                }
            Library(id = view.id, name = view.name.orEmpty(), kind = kind)
        }
    }

    // The three lists, and the requests for shows they do not settle, are needed for a correct row:
    // any failure fails it.
    override suspend fun continueWatching(keepDays: Int?): Outcome<List<Item>> =
        connection.withUser {
            coroutineScope {
                val resume = async {
                    api.resumeItems(
                            userId = userId,
                            mediaTypes = listOf("Video"),
                            includeItemTypes = listOf(ItemType.FILM, ItemType.EPISODE),
                        )
                        .items
                        .map { it.toItem() }
                }
                val nextUp = async {
                    nextUp(showId = null, fields = emptyList(), keepDays = keepDays).map {
                        it.toItem()
                    }
                }
                val recentlyPlayed = async {
                    recentlyPlayedEpisodes(parentId = null, limit = RECENTLY_PLAYED_WINDOW)
                }
                continueWatching(
                    resume.await(),
                    nextUp.await(),
                    recentlyPlayed.await(),
                    lastPlayed = { show ->
                        recentlyPlayedEpisodes(parentId = show.toId(), limit = 1).firstOrNull()
                    },
                    episodesFrom = { show, episode, limit ->
                        episodesInOrder(
                                show.toId(),
                                fields = emptyList(),
                                from = episode.toId(),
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
            if (slides.all { it.isFailure })
                slides.firstOrNull()?.exceptionOrNull()?.let { throw it }
            slides.mapNotNull { it.getOrNull() }
        }

    override suspend fun latestFilms(): Outcome<List<Item>> = connection.withUser {
        api.items(
                userId = userId,
                recursive = true,
                includeItemTypes = listOf(ItemType.FILM),
                sortBy = listOf("PremiereDate"),
                sortOrder = listOf("Descending"),
                limit = HOME_ROW_SIZE,
                enableUserData = true,
                enableTotalRecordCount = false,
            )
            .items
            .map { it.toItem() }
    }

    // The server has no order of shows by their last season: the seasons are asked, most recent
    // first, and each show keeps its first one. A season to come has a later date: left out.
    override suspend fun latestShows(): Outcome<List<Item>> = connection.withUser {
        val seasons =
            api.items(
                    userId = userId,
                    recursive = true,
                    includeItemTypes = listOf(ItemType.SEASON),
                    sortBy = listOf("PremiereDate"),
                    sortOrder = listOf("Descending"),
                    limit = HOME_ROW_SIZE * SEASONS_PER_SHOW,
                    maxPremiereDate = offsetDateTime(Clock.System.now()),
                    enableUserData = true,
                    enableTotalRecordCount = false,
                )
                .items
                .map { it.toItem() }
        asShows(latestSeasonOfEachShow(seasons).take(HOME_ROW_SIZE))
    }

    // The server's "latest" list gives no film when no library is named (12.4): films and
    // episodes are asked apart, so that a season added at once does not push the films out.
    override suspend fun recentlyAdded(hideWatched: Boolean): Outcome<List<Item>> =
        connection.withUser {
            coroutineScope {
                val films = async { lastAdded(ItemType.FILM, HOME_ROW_SIZE, hideWatched) }
                val episodes = async {
                    lastAdded(ItemType.EPISODE, HOME_ROW_SIZE * EPISODES_PER_SHOW, hideWatched)
                }
                asShows(lastAddedFirst(films.await(), episodes.await()).take(HOME_ROW_SIZE))
            }
        }
}

/**
 * The [type] items of every library with the date they were added, last added first. An episode
 * carries its show's poster: the row shows posters, and its own primary image is a still.
 * [hideWatched]: only what the user has not watched.
 */
private suspend fun Connection.Signed.lastAdded(
    type: String,
    limit: Int,
    hideWatched: Boolean,
): List<Pair<Item, String?>> =
    api.items(
            userId = userId,
            recursive = true,
            includeItemTypes = listOf(type),
            sortBy = listOf("DateCreated"),
            sortOrder = listOf("Descending"),
            limit = limit,
            fields = listOf("DateCreated"),
            watched = false.takeIf { hideWatched },
            enableUserData = true,
            enableTotalRecordCount = false,
        )
        .items
        .map { dto ->
            val item = dto.toItem()
            val drawn =
                if (type == ItemType.EPISODE)
                    item.copy(primaryImage = dto.showPoster() ?: item.primaryImage)
                else item
            drawn to dto.dateCreated
        }

/**
 * "Recently added" from [films] and [episodes], each with the date it was added and last added
 * first: the films and, for each show, its last added episode, last added first.
 */
internal fun lastAddedFirst(
    films: List<Pair<Item, String?>>,
    episodes: List<Pair<Item, String?>>,
): List<Item> =
    (films + episodes.distinctBy { (episode, _) -> episode.showId ?: episode.id })
        // The server writes every date the same way: their text order is their order in time.
        .sortedByDescending { (_, added) -> added.orEmpty() }
        .map { (item, _) -> item }

/** How many cards a row of Home asks. */
private const val HOME_ROW_SIZE = 20

/** Seasons asked per card of "Latest releases" of shows: a show on air can have several recent. */
private const val SEASONS_PER_SHOW = 3

/** Episodes asked per card of "Recently added": a show often gets several at once. */
private const val EPISODES_PER_SHOW = 5

/** The first season of each show in [seasons], in their order; specials are left out. */
internal fun latestSeasonOfEachShow(seasons: List<Item>): List<Item> =
    seasons.filter { it.showId != null && it.seasonNumber != 0 }.distinctBy { it.showId }

/**
 * [entries] with, for the Episode and Season ones, their show's watch state. Secondary: without it
 * the entries keep their own.
 */
private suspend fun Connection.Signed.asShows(entries: List<Item>): List<Item> {
    val showIds =
        entries
            .filter { it.kind == ItemKind.Episode || it.kind == ItemKind.Season }
            .mapNotNull { it.showId }
            .distinct()
    val shows =
        if (showIds.isEmpty()) emptyMap()
        else
            secondary(emptyMap()) {
                api.items(
                        userId = userId,
                        ids = showIds.map { it.toId() },
                        enableUserData = true,
                        enableImages = false,
                        enableTotalRecordCount = false,
                    )
                    .items
                    .associate { it.id to it.userData.toWatchState() }
            }
    return withShowWatch(entries, shows)
}

/**
 * Episode and Season entries drawn as their show take the show's watch state ([shows] by show id).
 */
internal fun withShowWatch(latest: List<Item>, shows: Map<String, WatchState>): List<Item> =
    latest.map { item ->
        val show = shows[item.showId]
        if ((item.kind == ItemKind.Episode || item.kind == ItemKind.Season) && show != null)
            item.copy(watch = show)
        else item
    }

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinLibrary(private val connection: Connection) : LibraryRepository {
    override suspend fun items(
        library: Library,
        view: LibraryView,
        startIndex: Int,
        limit: Int,
    ): Outcome<Page<Item>> = connection.withUser {
        val byName = view.sort == LibrarySort.Name
        titles(
                library,
                view,
                sortBy = listOfNotNull(view.sort.serverName(library.kind), "SortName"),
                sortOrder = if (byName) listOf("Ascending") else listOf("Descending", "Ascending"),
                startIndex = startIndex,
                limit = limit,
                enableUserData = true,
                enableImages = true,
            )
            .toPage()
    }

    // One call with sort names only: on a 623-title library 0.3 MB in about 0.3 s, against about
    // 1.9 s for 26 count calls 4 at a time (measured on server 12.4).
    override suspend fun letterStarts(
        library: Library,
        view: LibraryView,
    ): Outcome<List<LetterStart>> = connection.withUser {
        letterStarts(
            titles(
                    library,
                    view,
                    fields = listOf("SortName"),
                    enableTotalRecordCount = false,
                )
                .items
                .map { it.sortName ?: it.name.orEmpty() },
        )
    }

    override suspend fun indexOfLetter(
        library: Library,
        view: LibraryView,
        letter: Char,
    ): Outcome<Int> {
        if (letter == '#') return Outcome.Success(0)
        if (letter !in 'A'..'Z') return Outcome.Failure(DataError.Unexpected)
        return connection.withUser {
            // Number of items whose sort name is before the letter = index of the first item at
            // that letter.
            titles(library, view, nameLessThan = letter.toString(), limit = 0).totalRecordCount
        }
    }

    override suspend fun filters(library: Library): Outcome<LibraryFilters> = connection.withUser {
        val filters = api.filters(userId, library.id.toId(), LIBRARY_ITEM_TYPES)
        LibraryFilters(
            filters.genres.distinct().sortedBy { it.lowercase() },
            filters.years.map { it / DECADE * DECADE }.distinct().sortedDescending(),
        )
    }

    /** The titles of [library] that the filters of [view] let through. */
    private suspend fun Connection.Signed.titles(
        library: Library,
        view: LibraryView,
        sortBy: List<String> = emptyList(),
        sortOrder: List<String> = emptyList(),
        startIndex: Int? = null,
        limit: Int? = null,
        fields: List<String> = emptyList(),
        nameLessThan: String? = null,
        enableUserData: Boolean = false,
        enableImages: Boolean = false,
        enableTotalRecordCount: Boolean = true,
    ): BaseItemDtoQueryResult =
        api.items(
            userId = userId,
            parentId = library.id.toId(),
            recursive = true,
            includeItemTypes = LIBRARY_ITEM_TYPES,
            sortBy = sortBy,
            sortOrder = sortOrder,
            startIndex = startIndex,
            limit = limit,
            fields = fields,
            nameLessThan = nameLessThan,
            watched = view.watched,
            genres = view.genres.toList(),
            years = view.decades.flatMap { it until it + DECADE },
            enableUserData = enableUserData,
            enableImages = enableImages,
            enableTotalRecordCount = enableTotalRecordCount,
        )
}

/** The server's name of this sort, which goes before the one by name; null by name. */
private fun LibrarySort.serverName(kind: LibraryKind): String? =
    when (this) {
        LibrarySort.Name -> null
        // The date of a show's last added episode; a film has none.
        LibrarySort.RecentlyAdded ->
            if (kind == LibraryKind.Shows) "DateLastContentAdded" else "DateCreated"
        LibrarySort.ReleaseDate -> "PremiereDate"
        LibrarySort.Rating -> "CommunityRating"
    }

/** Years in a decade. */
private const val DECADE = 10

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
            suspend fun items(type: String) =
                api.items(
                    userId = userId,
                    searchTerm = text,
                    includeItemTypes = listOf(type),
                    recursive = true,
                    limit = limit,
                    enableUserData = true,
                    enableTotalRecordCount = true,
                )
            val result =
                when (kind) {
                    SearchKind.Films -> items(ItemType.FILM)
                    SearchKind.Shows -> items(ItemType.SHOW)
                    SearchKind.Episodes -> items(ItemType.EPISODE)
                    SearchKind.People -> api.persons(limit, text, userId)
                }
            result.toPage()
        }
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinImages(private val connection: Connection) : ImageUrls {
    // Item image GET endpoints carry no [Authorize] attribute on server 12.4 (ImageController), so
    // the URL holds no token. No format is forced: a resized transparent original (PNG, WebP, GIF)
    // comes back as WebP when the request accepts it, else as PNG, so a logo keeps its transparency
    // (ImageProcessor.GetOutputFormat).
    override fun url(image: Image, maxWidth: Int, maxHeight: Int): String? {
        val api = connection.current.value?.api ?: return null
        return api.itemImageUrl(
            // What is not an id gives no URL.
            itemId = image.itemId.toIdOrNull() ?: return null,
            imageType = image.type.serverName(),
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            tag = image.tag,
            imageIndex = image.index.takeIf { image.type == ImageType.Chapter || it > 0 },
        )
    }
}
