package dev.naison.crossfin.ui

import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.FeaturedTitle
import dev.naison.crossfin.core.Film
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageType
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Person
import dev.naison.crossfin.core.Show
import dev.naison.crossfin.core.WatchState
import kotlinx.coroutines.CompletableDeferred
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** [HomeRepository] for view model tests. [librariesAnswer] keeps the load waiting until completed. */
class FakeHome : HomeRepository {
    var librariesAnswer = CompletableDeferred<Outcome<List<Library>>>()
    var continueAnswer: Outcome<List<Item>> = Outcome.Success(emptyList())
    var featuredAnswer: Outcome<List<FeaturedTitle>> = Outcome.Success(emptyList())
    var latestAnswer: (String) -> Outcome<List<Item>> = { Outcome.Success(emptyList()) }
    var loads = 0

    override suspend fun libraries(): Outcome<List<Library>> {
        loads++
        return librariesAnswer.await()
    }

    override suspend fun continueWatching() = continueAnswer

    override suspend fun latest(libraryId: String) = latestAnswer(libraryId)

    override suspend fun featured(libraries: List<Library>) = featuredAnswer
}

/** [DetailsRepository] for view model tests: only [show] answers. */
class FakeDetails : DetailsRepository {
    var showAnswer: Outcome<Show> = Outcome.Failure(dev.naison.crossfin.core.DataError.NotFound)

    override suspend fun show(id: String) = showAnswer

    override suspend fun episodes(showId: String, seasonId: String): Outcome<List<Episode>> = error("not used")

    override suspend fun film(id: String): Outcome<Film> = error("not used")

    override suspend fun person(id: String): Outcome<Person> = error("not used")

    override suspend fun setWatched(itemId: String, watched: Boolean): Outcome<Unit> = error("not used")
}

/** Gives "url:<item id>" for any picture. */
object FakeImages : ImageUrls {
    override fun url(image: Image, maxWidth: Int, maxHeight: Int) = "url:${image.itemId}"
}

val FILMS = Library("films", "Films", LibraryKind.Movies)
val SHOWS = Library("shows", "Séries", LibraryKind.Shows)

fun item(
    id: String,
    kind: ItemKind = ItemKind.Movie,
    name: String = id,
    position: Duration = Duration.ZERO,
    runtime: Duration? = 100.minutes,
    seriesId: String? = null,
    season: Int? = null,
    episode: Int? = null,
    unplayed: Int? = null,
) = Item(
    id = id,
    kind = kind,
    name = name,
    sortName = name,
    year = 2026,
    runtime = runtime,
    seriesId = seriesId,
    seriesName = seriesId?.let { "Show $it" },
    seasonNumber = season,
    episodeNumber = episode,
    watch = WatchState(played = false, position = position, unplayedCount = unplayed, lastPlayed = null),
    primaryImage = Image(id, ImageType.Primary, "t"),
    thumbImage = null,
    backdropImage = Image(id, ImageType.Backdrop, "t"),
)

fun featured(item: Item, logo: Boolean = false) =
    FeaturedTitle(item, "Summary", listOf("Adventure"), if (logo) Image(item.id, ImageType.Logo, "t") else null)

fun show(id: String, startEpisode: Episode?) = Show(
    id = id, name = id, startYear = null, endYear = null, genres = emptyList(), officialRating = null, overview = null,
    watch = WatchState(false, Duration.ZERO, null, null), primaryImage = null, backdropImage = null, logo = null,
    seasons = emptyList(), cast = emptyList(), startEpisode = startEpisode,
)

fun episode(id: String, position: Duration) = Episode(
    id = id, name = id, seasonId = null, seasonNumber = 1, number = 1, runtime = null, overview = null,
    watch = WatchState(false, position, null, null), image = null, guestStars = emptyList(),
)
