package dev.naison.crossfin.core

import kotlinx.serialization.Serializable

interface HomeRepository {
    suspend fun libraries(): Outcome<List<Library>>

    /**
     * "Continue watching": films and episodes in progress plus, for each show being watched, the
     * episode right after its most recently played one in episode order, watched or not, so a
     * rewatch goes on from where it is; an episode stopped in its first minutes comes again.
     * Nothing after a show's last episode. One entry per show, the most recent activity winning;
     * most recently played first. An entry in progress has [WatchState.position] above zero; a next
     * episode has zero. [keepDays]: a show whose last play is older leaves the next episodes ("Keep
     * a show in “Continue watching”"); null: no limit.
     */
    suspend fun continueWatching(keepDays: Int? = null): Outcome<List<Item>>

    /** "Latest releases" of films: the films of every library, most recent release date first. */
    suspend fun latestFilms(): Outcome<List<Item>>

    /**
     * "Latest releases" of shows: one entry per show, ordered by the first air date of its most
     * recent season that has aired, most recent first; specials do not count. The entries are
     * Season items, drawn as their show as in [recentlyAdded].
     */
    suspend fun latestShows(): Outcome<List<Item>>

    /**
     * "Recently added": the films and shows of every library, last added first. A show is one
     * entry: its last added episode, drawn as its show, with its show's poster as
     * [Item.primaryImage] and its show's [Item.watch] (episodes left in
     * [WatchState.unwatchedCount], all watched in [WatchState.watched]). The shows' watch states
     * are a second request, which needs the first; if it fails, entries keep their own.
     * [hideWatched]: only what the user has not watched ("Hide watched titles in “Recently
     * added”").
     */
    suspend fun recentlyAdded(hideWatched: Boolean = false): Outcome<List<Item>>

    /**
     * The Home carousel: for each of [libraries], in that order, its film or show with the most
     * recent release date. A library without any gives no slide. "Play" on a show slide plays
     * [Show.startEpisode]. Libraries are asked at the same time; a library whose request fails
     * gives no slide. The call fails only when every library failed, or on
     * [DataError.Unauthorized].
     */
    suspend fun featured(libraries: List<Library>): Outcome<List<FeaturedTitle>>
}

/**
 * A carousel slide: the card fields plus what the hero adds. The picture is [Item.backdropImage];
 * [logo] is the title's logo (transparent), null when it has none. [running]: a show the server
 * marks as continuing.
 */
data class FeaturedTitle(
    val item: Item,
    val overview: String?,
    val genres: List<String>,
    val logo: Image?,
    val running: Boolean = false,
)

interface LibraryRepository {
    /**
     * Films and shows of a library that the filters of [view] let through, in the order of its
     * sort. By name it is the sort name ("matrix" for "The Matrix"), and titles equal in another
     * sort follow it too.
     */
    suspend fun items(
        library: Library,
        view: LibraryView,
        startIndex: Int,
        limit: Int,
    ): Outcome<Page<Item>>

    /**
     * Position in [items], sorted by name, of the first item whose name starts with [letter] (A to
     * Z). '#' gives 0.
     */
    suspend fun indexOfLetter(library: Library, view: LibraryView, letter: Char): Outcome<Int>

    /**
     * The letter rail of a library sorted by name, in one call: '#' then A to Z, each with the
     * position in [items] of its first title (the same value as [indexOfLetter]) and whether it has
     * any title. A failure fails the whole rail.
     */
    suspend fun letterStarts(library: Library, view: LibraryView): Outcome<List<LetterStart>>

    /** What the titles of a library can be filtered by. */
    suspend fun filters(library: Library): Outcome<LibraryFilters>
}

/** The choices of "Sort by" in a library; all but [Name] go from the highest or latest down. */
enum class LibrarySort {
    Name,

    /** For a show, the last time an episode was added. */
    RecentlyAdded,
    ReleaseDate,
    Rating,
}

/**
 * How a library is shown ("Sort and filter"). [watched]: only what is watched, or not; null: all.
 * [genres]: the titles with at least one of them; [decades], by their first year: the titles of any
 * of them; empty: all.
 */
@Serializable
data class LibraryView(
    val sort: LibrarySort = LibrarySort.Name,
    val watched: Boolean? = null,
    val genres: Set<String> = emptySet(),
    val decades: Set<Int> = emptySet(),
) {
    /** How many of "Watched", "Genre" and "Decade" are on. */
    val filterCount: Int
        get() = listOf(watched != null, genres.isNotEmpty(), decades.isNotEmpty()).count { it }
}

/**
 * The [genres] of a library's titles by name, and their [decades], by their first year, the latest
 * first.
 */
data class LibraryFilters(
    val genres: List<String> = emptyList(),
    val decades: List<Int> = emptyList(),
)

/**
 * [index]: position in [LibraryRepository.items] where [letter] starts. A letter without titles has
 * none to show.
 */
data class LetterStart(val letter: Char, val index: Int, val hasTitles: Boolean)

enum class SearchKind {
    Films,
    Shows,
    Episodes,
    People,
}

interface SearchRepository {
    /** [Page.totalCount] is the count the server gives. */
    suspend fun search(text: String, kind: SearchKind, limit: Int): Outcome<Page<Item>>
}

interface ImageUrls {
    /**
     * URL of [image] no larger than the given size in pixels. Needs no authentication. Null when
     * nobody is signed in.
     */
    fun url(image: Image, maxWidth: Int, maxHeight: Int): String?
}
