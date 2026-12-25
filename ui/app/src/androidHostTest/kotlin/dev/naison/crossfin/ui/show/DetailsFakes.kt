package dev.naison.crossfin.ui.show

import dev.naison.crossfin.core.Credit
import dev.naison.crossfin.core.CreditType
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.Film
import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageType
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Person
import dev.naison.crossfin.core.Season
import dev.naison.crossfin.core.Show
import dev.naison.crossfin.core.WatchState
import dev.naison.crossfin.ui.played
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred

/**
 * [DetailsRepository] for view model tests. [calls] lists every call. A [CompletableDeferred]
 * answer keeps the call waiting until the test completes it.
 */
class FakeDetailsRepository : DetailsRepository {
    val calls = mutableListOf<String>()
    var showAnswer = CompletableDeferred<Outcome<Show>>()
    var episodesAnswer: suspend (String) -> Outcome<List<Episode>> = {
        Outcome.Failure(DataError.NotFound)
    }
    var filmAnswer = CompletableDeferred<Outcome<Film>>()
    var personAnswer = CompletableDeferred<Outcome<Person>>()
    var watchedAnswer = CompletableDeferred<Outcome<Unit>>()
    var seasonsAnswer: suspend (String) -> Outcome<List<Season>> = {
        Outcome.Failure(DataError.NotFound)
    }

    override suspend fun show(id: String): Outcome<Show> {
        calls += "show $id"
        return showAnswer.await()
    }

    override suspend fun episodes(showId: String, seasonId: String): Outcome<List<Episode>> {
        calls += "episodes $seasonId"
        return episodesAnswer(seasonId)
    }

    override suspend fun seasons(showId: String): Outcome<List<Season>> {
        calls += "seasons $showId"
        return seasonsAnswer(showId)
    }

    override suspend fun film(id: String): Outcome<Film> {
        calls += "film $id"
        return filmAnswer.await()
    }

    override suspend fun person(id: String): Outcome<Person> {
        calls += "person $id"
        return personAnswer.await()
    }

    override suspend fun setWatched(itemId: String, watched: Boolean): Outcome<Unit> {
        calls += "watched $itemId $watched"
        return watchedAnswer.await()
    }
}

fun watch(played: Boolean = false, position: Duration = Duration.ZERO) =
    WatchState(played, position, null, null)

fun ep(season: Int, number: Int, played: Boolean = false, position: Duration = Duration.ZERO) =
    Episode(
        id = "s${season}e$number",
        name = "Episode $number",
        seasonId = "s$season",
        seasonNumber = season,
        number = number,
        runtime = 22.minutes,
        overview = "Summary $number",
        watch = watch(played, position),
        image = Image("s${season}e$number", ImageType.Primary, "t"),
        guestStars = listOf(credit("g$season$number", CreditType.GuestStar)),
    )

fun credit(id: String, type: CreditType = CreditType.Actor) =
    Credit(id, "Name $id", "Role $id", type, Image(id, ImageType.Primary, "t"))

fun testShow(startEpisode: Episode?, seasons: Int = 2) =
    Show(
        id = "show",
        name = "New Girl",
        startYear = 2011,
        endYear = 2018,
        genres = listOf("Comedy"),
        officialRating = "TV-14",
        overview = null,
        watch = watch(),
        primaryImage = null,
        backdropImage = Image("show", ImageType.Backdrop, "t"),
        logo = null,
        seasons = (1..seasons).map { Season("s$it", "Season $it", it, watch()) },
        cast = listOf(credit("a1"), credit("a2")),
        startEpisode = startEpisode,
    )
