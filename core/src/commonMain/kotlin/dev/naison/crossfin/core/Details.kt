package dev.naison.crossfin.core

import kotlin.time.Duration

enum class CreditType {
    Actor,
    GuestStar,
    Director,
    Writer,
    Producer,
    Composer,
    Other,
}

/** A person in the cast or crew of an item. */
data class Credit(
    val personId: String,
    val name: String,
    /** The character, for actors and guest stars. */
    val character: String?,
    val type: CreditType,
    val image: Image?,
)

data class Season(val id: String, val name: String, val number: Int?, val watch: WatchState)

/** The count of "N seasons": specials (season 0) are not counted (HandNew14). */
fun List<Season>.countWithoutSpecials(): Int = count { it.number != 0 }

data class Episode(
    val id: String,
    val name: String,
    val seasonId: String?,
    val seasonNumber: Int?,
    val number: Int?,
    val runtime: Duration?,
    val overview: String?,
    val watch: WatchState,
    val image: Image?,
    val guestStars: List<Credit>,
)

data class Show(
    val id: String,
    val name: String,
    val startYear: Int?,
    val endYear: Int?,
    val genres: List<String>,
    val officialRating: String?,
    val overview: String?,
    val watch: WatchState,
    val primaryImage: Image?,
    val backdropImage: Image?,
    /** The show's title as a transparent picture, null when it has none. */
    val logo: Image?,
    /** Those with episodes. Empty when the request for them failed. */
    val seasons: List<Season>,
    val cast: List<Credit>,
    /**
     * The episode the screen opens on, by the rule of [HomeRepository.continueWatching] for this
     * show: its most recently played episode when it is in progress or was stopped in its first
     * minutes, else the episode right after it in episode order, watched or not, so a rewatch goes
     * on from where it is. Season 1 episode 1 (the first episode when there is no season 1) for a
     * show never played or whose most recently played episode is its last one. Null when the show
     * has no episode, or when the requests for it failed.
     */
    val startEpisode: Episode?,
)

enum class HdrFormat {
    Hdr10,
    Hdr10Plus,
    DolbyVision,
    Hlg,
}

/** Facts of the main video and default audio stream, for the badges of the film detail. */
data class MediaFacts(
    val width: Int?,
    val height: Int?,
    val hdr: HdrFormat?,
    val audioCodec: String?,
    /** For example "DTS-HD MA". */
    val audioProfile: String?,
    /** For example "5.1". */
    val audioChannelLayout: String?,
)

data class Film(
    val id: String,
    val name: String,
    val year: Int?,
    val officialRating: String?,
    val runtime: Duration?,
    val genres: List<String>,
    val overview: String?,
    val watch: WatchState,
    val primaryImage: Image?,
    val backdropImage: Image?,
    /** The film's title as a transparent picture, null when it has none. */
    val logo: Image?,
    val media: MediaFacts?,
    val directors: List<Credit>,
    val cast: List<Credit>,
)

data class Date(val year: Int, val month: Int, val day: Int)

/** An item a person worked on, with what they did in it. */
data class PersonCredit(val item: Item, val character: String?, val types: List<CreditType>)

data class Person(
    val id: String,
    val name: String,
    val birthDate: Date?,
    val birthPlace: String?,
    val overview: String?,
    val image: Image?,
    val films: List<PersonCredit>,
    val shows: List<PersonCredit>,
    val episodes: List<PersonCredit>,
)

interface DetailsRepository {
    /**
     * The show item, its seasons and its most recently played episode are asked at the same time;
     * the episode after that one, when needed, is asked next. Only the show item, or
     * [DataError.Unauthorized] from any of them, fails the call; see [Show.seasons] and
     * [Show.startEpisode].
     */
    suspend fun show(id: String): Outcome<Show>

    suspend fun episodes(showId: String, seasonId: String): Outcome<List<Episode>>

    /** The seasons of a show that have episodes, without the show item. */
    suspend fun seasons(showId: String): Outcome<List<Season>>

    suspend fun film(id: String): Outcome<Film>

    /**
     * The person and the three credit lists are asked at the same time. A failed list is empty;
     * only the person item, or [DataError.Unauthorized] from any request, fails the call.
     */
    suspend fun person(id: String): Outcome<Person>

    /**
     * Marks the item watched or not; the server clears its resume position either way (server 12.4
     * BaseItem.MarkPlayed and MarkUnplayed).
     */
    suspend fun setWatched(itemId: String, watched: Boolean): Outcome<Unit>
}
