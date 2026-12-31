package dev.naison.crossfin.ui.home

import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.FeaturedTitle
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.HomeRow
import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageType
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Show
import dev.naison.crossfin.core.WatchState
import kotlin.time.Duration
import kotlinx.coroutines.CompletableDeferred

/**
 * [HomeRepository] for view model tests. [librariesAnswer] keeps the load waiting until completed;
 * the other parts wait for their gate. [calls]: the requests made, in order; a row of posters is
 * its [HomeRow] id, which [latestAnswer] gets.
 */
class FakeHome : HomeRepository {
    var librariesAnswer = CompletableDeferred<Outcome<List<Library>>>()
    var continueAnswer: Outcome<List<Item>> = Outcome.Success(emptyList())
    var featuredAnswer: Outcome<List<FeaturedTitle>> = Outcome.Success(emptyList())
    var latestAnswer: (String) -> Outcome<List<Item>> = { Outcome.Success(emptyList()) }
    var continueGate = CompletableDeferred(Unit)
    var featuredGate = CompletableDeferred(Unit)
    var latestGate = CompletableDeferred(Unit)
    val calls = mutableListOf<String>()

    /** The arguments of the last "Continue watching" and "Recently added" requests. */
    var keepDays: Int? = null
    var hideWatched = false

    override suspend fun libraries(): Outcome<List<Library>> {
        calls += "libraries"
        return librariesAnswer.await()
    }

    override suspend fun continueWatching(keepDays: Int?): Outcome<List<Item>> {
        calls += "continue"
        this.keepDays = keepDays
        continueGate.await()
        return continueAnswer
    }

    override suspend fun latestFilms() = posters(HomeRow.LATEST_FILMS)

    override suspend fun latestShows() = posters(HomeRow.LATEST_SHOWS)

    override suspend fun recentlyAdded(hideWatched: Boolean): Outcome<List<Item>> {
        this.hideWatched = hideWatched
        return posters(HomeRow.RECENTLY_ADDED)
    }

    private suspend fun posters(row: String): Outcome<List<Item>> {
        calls += row
        latestGate.await()
        return latestAnswer(row)
    }

    override suspend fun featured(libraries: List<Library>): Outcome<List<FeaturedTitle>> {
        calls += "featured"
        featuredGate.await()
        return featuredAnswer
    }
}

fun featured(item: Item, logo: Boolean = false) =
    FeaturedTitle(
        item,
        "Summary",
        listOf("Adventure"),
        if (logo) Image(item.id, ImageType.Logo, "t") else null,
    )

fun show(id: String, startEpisode: Episode?) =
    Show(
        id = id,
        name = id,
        startYear = null,
        endYear = null,
        genres = emptyList(),
        officialRating = null,
        overview = null,
        watch = WatchState(false, Duration.ZERO, null, null),
        primaryImage = null,
        backdropImage = null,
        logo = null,
        seasons = emptyList(),
        cast = emptyList(),
        startEpisode = startEpisode,
    )

fun episode(id: String, position: Duration) =
    Episode(
        id = id,
        name = id,
        seasonId = null,
        seasonNumber = 1,
        number = 1,
        runtime = null,
        overview = null,
        watch = WatchState(false, position, null, null),
        image = null,
        guestStars = emptyList(),
    )
