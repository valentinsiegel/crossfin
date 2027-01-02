package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.Film
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Person
import dev.naison.crossfin.core.PersonCredit
import dev.naison.crossfin.core.Season
import dev.naison.crossfin.core.Show
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlin.time.Clock
import kotlin.time.Duration
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

internal val EPISODE_FIELDS: List<String> = listOf("Overview", "People")

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinDetails(private val connection: Connection) : DetailsRepository {
    override suspend fun show(id: String): Outcome<Show> = connection.withUser {
        val showId = id.toId()
        coroutineScope {
            val seasons = async { secondary(emptyList()) { seasons(showId) } }
            val startEpisode = async { secondary(null) { startEpisode(showId) } }
            val item = api.item(showId, userId)
            Show(
                id = id,
                name = item.name.orEmpty(),
                startYear = item.productionYear,
                endYear = item.endDate?.toInstantOrNull()?.utcYear(),
                genres = item.genres.orEmpty(),
                officialRating = item.officialRating,
                overview = item.overview,
                watch = item.userData.toWatchState(),
                primaryImage = item.primaryImage(),
                backdropImage = item.backdropImage(),
                logo = item.logoImage(),
                seasons = seasons.await(),
                cast = item.cast(),
                startEpisode = startEpisode.await(),
            )
        }
    }

    /**
     * See [Show.startEpisode]; the rule of continueWatching() for one show. The next episode needs
     * the last played one first: two requests in a row. After the show's last episode, and for a
     * show without a season 1, one more request each.
     */
    private suspend fun Connection.Signed.startEpisode(showId: String): Episode? {
        val last =
            api.items(
                    userId = userId,
                    parentId = showId,
                    recursive = true,
                    includeItemTypes = listOf(ItemType.EPISODE),
                    sortBy = listOf("DatePlayed"),
                    sortOrder = listOf("Descending"),
                    limit = 1,
                    fields = EPISODE_FIELDS,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                )
                .items
                .firstOrNull()
        val watch = last?.userData.toWatchState()
        val start =
            when {
                // Sorted by play date, a show never played still gives an episode.
                last == null || watch.lastPlayed == null -> null
                // Not watched and without a position: stopped in its first minutes, where the
                // server keeps none (UserDataManager.UpdatePlayState, 12.4).
                watch.position > Duration.ZERO || !watch.watched -> last
                else ->
                    episodesInOrder(showId, EPISODE_FIELDS, from = last.id, limit = 2).getOrNull(1)
            }
        return (start
                ?: episodesInOrder(showId, EPISODE_FIELDS, season = 1).firstOrNull()
                ?: episodesInOrder(showId, EPISODE_FIELDS).firstOrNull())
            ?.toEpisode()
    }

    override suspend fun episodes(showId: String, seasonId: String): Outcome<List<Episode>> =
        connection.withUser {
            api.episodes(
                    showId = showId.toId(),
                    userId = userId,
                    seasonId = seasonId.toId(),
                    fields = EPISODE_FIELDS,
                    enableUserData = true,
                )
                .items
                .map { it.toEpisode() }
        }

    override suspend fun seasons(showId: String): Outcome<List<Season>> = connection.withUser {
        seasons(showId.toId())
    }

    private suspend fun Connection.Signed.seasons(showId: String): List<Season> =
        api.seasons(showId, userId, fields = listOf("ChildCount"))
            .items
            // The server also lists a season whose folder has no episode.
            .filter { it.childCount != 0 }
            .map { it.toSeason() }

    override suspend fun film(id: String): Outcome<Film> = connection.withUser {
        val filmId = id.toId()
        coroutineScope {
            // GET /Items/{id} can answer an old watch state: the server reads it on a cached item
            // that progress reports do not always update (LibraryManager.GetItemById and
            // UserDataManager.GetUserData, 12.4). GET /Items does not.
            val userData = async {
                api.items(
                        userId = userId,
                        ids = listOf(filmId),
                        enableUserData = true,
                        enableImages = false,
                    )
                    .items
                    .firstOrNull()
                    ?.userData
            }
            val item = api.item(filmId, userId)
            val source = item.mediaSources?.firstOrNull()
            Film(
                id = id,
                name = item.name.orEmpty(),
                year = item.productionYear,
                officialRating = item.officialRating,
                runtime = item.runTimeTicks?.ticksToDuration(),
                genres = item.genres.orEmpty(),
                overview = item.overview,
                watch = (userData.await() ?: item.userData).toWatchState(),
                primaryImage = item.primaryImage(),
                backdropImage = item.backdropImage(),
                logo = item.logoImage(),
                media =
                    (source?.mediaStreams ?: item.mediaStreams)?.toMediaFacts(
                        source?.defaultAudioStreamIndex,
                    ),
                directors =
                    item.people
                        .orEmpty()
                        .filter { it.type == PersonType.DIRECTOR }
                        .map { it.toCredit() },
                cast = item.cast(),
            )
        }
    }

    override suspend fun person(id: String): Outcome<Person> = connection.withUser {
        val personId = id.toId()

        suspend fun credits(type: String): List<PersonCredit> =
            secondary(emptyList()) {
                api.items(
                        userId = userId,
                        personIds = listOf(personId),
                        includeItemTypes = listOf(type),
                        recursive = true,
                        sortBy = listOf("PremiereDate", "SortName"),
                        sortOrder = listOf("Descending", "Ascending"),
                        fields = listOf("People"),
                        enableUserData = true,
                    )
                    .items
                    .map { credited ->
                        val entries = credited.people.orEmpty().filter { it.id == personId }
                        PersonCredit(
                            item = credited.toItem(),
                            character = entries.firstNotNullOfOrNull { it.toCredit().character },
                            types = entries.map { it.type.toCreditType() }.distinct(),
                        )
                    }
            }

        coroutineScope {
            val films = async { credits(ItemType.FILM) }
            val shows = async { credits(ItemType.SHOW) }
            val episodes = async { credits(ItemType.EPISODE) }
            val item = api.item(personId, userId)
            Person(
                id = id,
                name = item.name.orEmpty(),
                birthDate = item.premiereDate?.toInstantOrNull()?.toDate(),
                birthPlace = item.productionLocations?.firstOrNull(),
                overview = item.overview,
                image = item.primaryImage(),
                films = films.await(),
                shows = shows.await(),
                episodes = episodes.await(),
            )
        }
    }

    override suspend fun setWatched(itemId: String, watched: Boolean): Outcome<Unit> =
        connection.withUser {
            // With no date the server keeps the item's old one (12.4 BaseItem.MarkPlayed): the
            // episode would not count as the show's last played, and "Continue watching" would
            // keep it. jellyfin-web sends the date too.
            if (watched) api.markWatched(itemId.toId(), userId, offsetDateTime(Clock.System.now()))
            else api.markUnwatched(itemId.toId(), userId)
        }
}
