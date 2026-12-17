package dev.naison.crossfin.core

interface HomeRepository {
    suspend fun libraries(): Outcome<List<Library>>

    /** Films and episodes started and not finished, most recently played first. */
    suspend fun resume(): Outcome<List<Item>>

    /** The next episode of each show being watched, in progress ones excluded, ordered by the show's last watch. */
    suspend fun nextUp(): Outcome<List<Item>>

    /**
     * Latest added items of a library. In a show library one entry per show, whose kind is Episode, Season
     * or Series depending on what was added.
     */
    suspend fun latest(libraryId: String): Outcome<List<Item>>
}

interface LibraryRepository {
    /** Films and shows of a library, sorted by name. */
    suspend fun items(libraryId: String, startIndex: Int, limit: Int): Outcome<Page<Item>>

    /** Position in [items] of the first item whose name starts with [letter] (A to Z). '#' gives 0. */
    suspend fun indexOfLetter(libraryId: String, letter: Char): Outcome<Int>
}

enum class SearchKind { Movies, Shows, Episodes, People }

interface SearchRepository {
    /** [Page.totalCount] is the count the server gives. */
    suspend fun search(text: String, kind: SearchKind, limit: Int): Outcome<Page<Item>>
}

interface ImageUrls {
    /** URL of [image] no larger than the given size in pixels. Needs no authentication. */
    fun url(image: Image, maxWidth: Int, maxHeight: Int): String
}
