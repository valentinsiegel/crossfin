package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.Film
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Person
import dev.naison.crossfin.core.PersonCredit
import dev.naison.crossfin.core.Season
import dev.naison.crossfin.core.Show
import dev.naison.crossfin.core.map
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import java.time.LocalDateTime
import kotlin.time.Duration
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.api.client.extensions.userDataApi
import org.jellyfin.sdk.model.UUID
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.PersonKind
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.serializer.toUUID

internal val episodeFields = listOf(ItemFields.OVERVIEW, ItemFields.PEOPLE)

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinDetails(private val connection: Connection) : DetailsRepository {
    override suspend fun show(id: String): Outcome<Show> = connection.withUser {
        val seriesId = id.toUUID()
        coroutineScope {
            val seasons = async {
                secondary(emptyList()) {
                    api.showApi
                        .getSeasons(seriesId, userId, enableUserData = true)
                        .content
                        .items
                        .map { it.toSeason() }
                }
            }
            val startEpisode = async { secondary(null) { startEpisode(seriesId) } }
            val item = api.libraryApi.getItem(seriesId, userId).content
            Show(
                id = id,
                name = item.name.orEmpty(),
                startYear = item.productionYear,
                endYear = item.endDate.orNullIfMissing()?.utcYear(),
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
     * the last played one first: two requests in a row.
     */
    private suspend fun Connection.Signed.startEpisode(seriesId: UUID): Episode? {
        val last =
            api.libraryApi
                .getItems(
                    userId = userId,
                    parentId = seriesId,
                    recursive = true,
                    includeItemTypes = listOf(BaseItemKind.EPISODE),
                    sortBy = listOf(ItemSortBy.DATE_PLAYED),
                    sortOrder = listOf(SortOrder.DESCENDING),
                    limit = 1,
                    fields = episodeFields,
                    enableUserData = true,
                    enableTotalRecordCount = false,
                )
                .content
                .items
                .firstOrNull()
        val watch = last?.userData.toWatchState()
        val start =
            when {
                // Sorted by play date, a show never played still gives an episode.
                last == null || watch.lastPlayed == null -> null
                // Not watched and without a position: stopped in its first minutes, where the
                // server keeps none
                // (UserDataManager.UpdatePlayState, 12.4).
                watch.position > Duration.ZERO || !watch.played -> last
                else ->
                    episodesInOrder(seriesId, episodeFields, from = last.id, limit = 2).getOrNull(1)
            }
        return (start
                ?: episodesInOrder(seriesId, episodeFields, season = 1).firstOrNull()
                ?: episodesInOrder(seriesId, episodeFields).firstOrNull())
            ?.toEpisode()
    }

    override suspend fun episodes(showId: String, seasonId: String): Outcome<List<Episode>> =
        connection.withUser {
            api.showApi
                .getEpisodes(
                    seriesId = showId.toUUID(),
                    userId = userId,
                    seasonId = seasonId.toUUID(),
                    fields = episodeFields,
                    enableUserData = true,
                )
                .content
                .items
                .map { it.toEpisode() }
        }

    override suspend fun seasons(showId: String): Outcome<List<Season>> = connection.withUser {
        api.showApi.getSeasons(showId.toUUID(), userId, enableUserData = true).content.items.map {
            it.toSeason()
        }
    }

    override suspend fun film(id: String): Outcome<Film> = connection.withUser {
        val filmId = id.toUUID()
        coroutineScope {
            // getItem can answer an old watch state: the server reads it on a cached item that
            // progress reports do
            // not always update (LibraryManager.GetItemById and UserDataManager.GetUserData, 12.4).
            // getItems does not.
            val userData = async {
                api.libraryApi
                    .getItems(
                        userId = userId,
                        ids = listOf(filmId),
                        enableUserData = true,
                        enableImages = false,
                    )
                    .content
                    .items
                    .firstOrNull()
                    ?.userData
            }
            val item = api.libraryApi.getItem(filmId, userId).content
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
                        .filter { it.type == PersonKind.DIRECTOR }
                        .map { it.toCredit() },
                cast = item.cast(),
            )
        }
    }

    override suspend fun person(id: String): Outcome<Person> = connection.withUser {
        val personId = id.toUUID()

        suspend fun credits(type: BaseItemKind): List<PersonCredit> =
            secondary(emptyList()) {
                api.libraryApi
                    .getItems(
                        userId = userId,
                        personIds = listOf(personId),
                        includeItemTypes = listOf(type),
                        recursive = true,
                        sortBy = listOf(ItemSortBy.PREMIERE_DATE, ItemSortBy.SORT_NAME),
                        sortOrder = listOf(SortOrder.DESCENDING, SortOrder.ASCENDING),
                        fields = listOf(ItemFields.PEOPLE),
                        enableUserData = true,
                    )
                    .content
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
            val films = async { credits(BaseItemKind.MOVIE) }
            val shows = async { credits(BaseItemKind.SERIES) }
            val episodes = async { credits(BaseItemKind.EPISODE) }
            val item = api.libraryApi.getItem(personId, userId).content
            Person(
                id = id,
                name = item.name.orEmpty(),
                birthDate = item.premiereDate.orNullIfMissing()?.toDate(),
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
        connection
            .withUser {
                // With no date the server keeps the item's old one (12.4 BaseItem.MarkPlayed): the
                // episode would not count as the
                // show's last played, and "Continue watching" would keep it. jellyfin-web sends the
                // date too.
                if (watched)
                    api.userDataApi
                        .markPlayedItem(itemId.toUUID(), userId, datePlayed = LocalDateTime.now())
                        .content
                else api.userDataApi.markUnplayedItem(itemId.toUUID(), userId).content
            }
            .map {}
}
