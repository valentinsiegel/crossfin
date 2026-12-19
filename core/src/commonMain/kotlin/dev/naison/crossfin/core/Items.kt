package dev.naison.crossfin.core

import kotlin.time.Duration
import kotlin.time.Instant

enum class ItemKind { Movie, Series, Season, Episode, Person, Other }

enum class ImageType { Primary, Backdrop, Thumb, Logo, Chapter }

/** A server image. Turn it into a URL with [ImageUrls]. [index] is the chapter's position for [ImageType.Chapter]. */
data class Image(val itemId: String, val type: ImageType, val tag: String, val index: Int = 0)

data class WatchState(
    val played: Boolean,
    val position: Duration,
    /** Episodes not watched yet, for a show or a season. */
    val unplayedCount: Int?,
    val lastPlayed: Instant?,
    /** For a show or a season: at least one of its episodes is marked played. */
    val anyPlayed: Boolean = false,
)

/** What a card shows. Episode fields are null for other kinds. */
data class Item(
    val id: String,
    val kind: ItemKind,
    val name: String,
    val year: Int?,
    val runtime: Duration?,
    val seriesId: String?,
    val seriesName: String?,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val watch: WatchState,
    /** The item's own poster; a season without one falls back to its show's. See also [HomeRepository.latest]. */
    val primaryImage: Image?,
    /** The item's own thumb, else its show's. */
    val thumbImage: Image?,
    /** The item's own backdrop, else its show's. */
    val backdropImage: Image?,
    /** The item's own logo (a film's or a show's title as a transparent picture). */
    val logo: Image? = null,
    val officialRating: String? = null,
    /** A show's last year; null while it runs or when the server does not know it. */
    val endYear: Int? = null,
    /** An episode's season. */
    val seasonId: String? = null,
    /** When the item was added to the server; asked only where a screen needs it. See [HomeRepository.latest]. */
    val dateAdded: Instant? = null,
)

data class Page<out T>(val items: List<T>, val startIndex: Int, val totalCount: Int)

/** Libraries whose server type is neither films nor shows are left out; null type is a mixed library. */
enum class LibraryKind { Movies, Shows, Mixed }

data class Library(val id: String, val name: String, val kind: LibraryKind)
