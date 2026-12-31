package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.WatchState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking

class ContinueWatchingTest {
    private fun at(day: Int) = Instant.parse("2026-12-${day.toString().padStart(2, '0')}T20:00:00Z")

    private fun film(id: String, lastPlayedOn: Int) =
        item(id, ItemKind.Film, null, null, null, 10.minutes, at(lastPlayedOn), watched = false)

    /**
     * [lastPlayedOn] without a [position] is an episode finished that day, unless [watched] says
     * otherwise.
     */
    private fun episode(
        id: String,
        show: String,
        season: Int,
        number: Int,
        position: Duration = Duration.ZERO,
        lastPlayedOn: Int? = null,
        watched: Boolean = lastPlayedOn != null && position == Duration.ZERO,
    ) = item(id, ItemKind.Episode, show, season, number, position, lastPlayedOn?.let(::at), watched)

    private fun item(
        id: String,
        kind: ItemKind,
        show: String?,
        season: Int?,
        number: Int?,
        position: Duration,
        lastPlayed: Instant?,
        watched: Boolean,
    ) =
        Item(
            id = id,
            kind = kind,
            name = id,
            year = null,
            runtime = null,
            showId = show,
            showName = show,
            seasonNumber = season,
            episodeNumber = number,
            watch =
                WatchState(
                    watched = watched,
                    position = position,
                    unwatchedCount = null,
                    lastPlayed = lastPlayed,
                ),
            primaryImage = null,
            thumbImage = null,
            backdropImage = null,
        )

    /** What the row asked for the shows its three lists did not settle. */
    private val asked = mutableListOf<String>()

    /**
     * [order]: each show's episodes in order, for the requests. [outside]: last played episodes
     * [recentlyPlayed] lacks.
     */
    private fun row(
        resume: List<Item> = emptyList(),
        nextUp: List<Item>,
        recentlyPlayed: List<Item>,
        order: List<Item> = emptyList(),
        outside: List<Item> = emptyList(),
    ) = runBlocking {
        continueWatching(
                resume,
                nextUp,
                recentlyPlayed,
                lastPlayed = { show ->
                    asked += "last $show"
                    outside.firstOrNull { it.showId == show }
                },
                episodesFrom = { show, episode, limit ->
                    asked += "from $episode"
                    order.filter { it.showId == show }.dropWhile { it.id != episode }.take(limit)
                },
            )
            .map { it.id }
    }

    @Test
    fun oneListSortedByLastPlay() {
        val result =
            row(
                resume =
                    listOf(
                        film("film", lastPlayedOn = 10),
                        episode("a5", "A", 1, 5, 3.minutes, lastPlayedOn = 12),
                    ),
                nextUp = listOf(episode("a6", "A", 1, 6), episode("b3", "B", 2, 3)),
                recentlyPlayed =
                    listOf(
                        episode("a5", "A", 1, 5, 3.minutes, lastPlayedOn = 12),
                        episode("b2", "B", 2, 2, lastPlayedOn = 11),
                    ),
            )
        assertEquals(listOf("a5", "b3", "film"), result)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun rewatchPicksTheEpisodeAfterTheLastPlayed() {
        // Show A: normal next up S3E1 (never watched), rewatch next up S2E13 (watched) after S2E12
        // played last.
        val result =
            row(
                nextUp = listOf(episode("s3e1", "A", 3, 1), episode("s2e13", "A", 2, 13)),
                recentlyPlayed =
                    listOf(
                        episode("s2e12", "A", 2, 12, lastPlayedOn = 15),
                        episode("s2e24", "A", 2, 24, lastPlayedOn = 1),
                    ),
            )
        assertEquals(listOf("s2e13"), result)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun rewatchDoesNotSkipAnEpisodeNotWatched() {
        // E3 played last, E4 not watched, E5 watched: the server proposes E5 (rewatch) and E6
        // (normal).
        val result =
            row(
                nextUp = listOf(episode("e5", "A", 1, 5), episode("e6", "A", 1, 6)),
                recentlyPlayed = listOf(episode("e3", "A", 1, 3, lastPlayedOn = 15)),
                order =
                    listOf(
                        episode("e3", "A", 1, 3),
                        episode("e4", "A", 1, 4),
                        episode("e5", "A", 1, 5),
                    ),
            )
        assertEquals(listOf("e4"), result)
        assertEquals(listOf("from e3"), asked)
    }

    @Test
    fun aSeasonChangeIsAsked() {
        val result =
            row(
                nextUp = listOf(episode("s2e1", "A", 2, 1)),
                recentlyPlayed = listOf(episode("s1e13", "A", 1, 13, lastPlayedOn = 15)),
                order = listOf(episode("s1e13", "A", 1, 13), episode("s2e1", "A", 2, 1)),
            )
        assertEquals(listOf("s2e1"), result)
        assertEquals(listOf("from s1e13"), asked)
    }

    @Test
    fun anEpisodeStoppedEarlyComesAgain() {
        // No position kept: E4 is not in the resume list. It is the server's candidate only without
        // later watched ones.
        val candidate =
            row(
                nextUp = listOf(episode("e4", "A", 1, 4)),
                recentlyPlayed =
                    listOf(episode("e4", "A", 1, 4, lastPlayedOn = 15, watched = false)),
            )
        assertEquals(listOf("e4"), candidate)
        assertEquals(emptyList(), asked)
        val fromTheOrder =
            row(
                nextUp = listOf(episode("e6", "A", 1, 6)),
                recentlyPlayed =
                    listOf(episode("e4", "A", 1, 4, lastPlayedOn = 15, watched = false)),
                order = listOf(episode("e4", "A", 1, 4), episode("e5", "A", 1, 5)),
            )
        assertEquals(listOf("e4"), fromTheOrder)
        assertEquals(listOf("from e4"), asked)
    }

    @Test
    fun mostRecentActivityWinsPerShow() {
        // S1E4 was left in progress, then S1E6 was finished later: S1E7 wins.
        val later =
            row(
                resume = listOf(episode("e4", "A", 1, 4, 5.minutes, lastPlayedOn = 2)),
                nextUp = listOf(episode("e7", "A", 1, 7)),
                recentlyPlayed = listOf(episode("e6", "A", 1, 6, lastPlayedOn = 3)),
            )
        assertEquals(listOf("e7"), later)

        // The episode in progress is the last played one: it wins over the next episode.
        val inProgress =
            row(
                resume = listOf(episode("e5", "A", 1, 5, 5.minutes, lastPlayedOn = 4)),
                nextUp = listOf(episode("e7", "A", 1, 7)),
                recentlyPlayed =
                    listOf(
                        episode("e5", "A", 1, 5, 5.minutes, lastPlayedOn = 4),
                        episode("e6", "A", 1, 6, lastPlayedOn = 3),
                    ),
            )
        assertEquals(listOf("e5"), inProgress)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun aShowOutsideTheRecentlyPlayedIsAsked() {
        val result =
            row(
                resume = listOf(film("film", lastPlayedOn = 10)),
                // C: last played on day 1, before what [recentlyPlayed] covers. B: played on day
                // 12.
                nextUp = listOf(episode("b3", "B", 2, 3), episode("c9", "C", 1, 9)),
                recentlyPlayed = listOf(episode("b2", "B", 2, 2, lastPlayedOn = 12)),
                outside = listOf(episode("c2", "C", 1, 2, lastPlayedOn = 1)),
                order = listOf(episode("c2", "C", 1, 2), episode("c3", "C", 1, 3)),
            )
        assertEquals(listOf("b3", "film", "c3"), result)
        assertEquals(listOf("last C", "from c2"), asked)
    }

    @Test
    fun showsWithoutPlayDateComeLastAndNothingAfterTheFinale() {
        val result =
            row(
                resume = listOf(film("film", lastPlayedOn = 1)),
                // C: no play date on the server; D: the last played episode is the finale.
                nextUp = listOf(episode("c2", "C", 1, 2), episode("d1", "D", 1, 1)),
                recentlyPlayed = listOf(episode("d10", "D", 1, 10, lastPlayedOn = 5)),
                order = listOf(episode("d10", "D", 1, 10)),
            )
        assertEquals(listOf("film", "c2"), result)
    }
}

class LatestWatchTest {
    private fun item(id: String, kind: ItemKind, show: String?, season: Int? = null) =
        Item(
            id = id,
            kind = kind,
            name = id,
            year = null,
            runtime = null,
            showId = show,
            showName = show,
            seasonNumber = season,
            episodeNumber = null,
            watch =
                WatchState(
                    watched = false,
                    position = Duration.ZERO,
                    unwatchedCount = null,
                    lastPlayed = null,
                ),
            primaryImage = null,
            thumbImage = null,
            backdropImage = null,
        )

    @Test
    fun episodeAndSeasonEntriesTakeTheirShowsWatchState() {
        val showA =
            WatchState(
                watched = false,
                position = Duration.ZERO,
                unwatchedCount = 6,
                lastPlayed = null,
            )
        val showB =
            WatchState(
                watched = true,
                position = Duration.ZERO,
                unwatchedCount = 0,
                lastPlayed = null,
            )
        val latest =
            listOf(
                item("ep", ItemKind.Episode, "A"),
                item("season", ItemKind.Season, "B"),
                item("series", ItemKind.Show, null),
                item("film", ItemKind.Film, null),
            )
        val result = withShowWatch(latest, mapOf("A" to showA, "B" to showB))
        assertEquals(
            listOf(showA, showB, latest[2].watch, latest[3].watch),
            result.map { it.watch },
        )
    }

    @Test
    fun eachShowKeepsItsMostRecentSeasonAndSpecialsDoNotCount() {
        // As the server gives them: most recent first.
        val seasons =
            listOf(
                item("a-specials", ItemKind.Season, "A", season = 0),
                item("b4", ItemKind.Season, "B", season = 4),
                item("a2", ItemKind.Season, "A", season = 2),
                item("b3", ItemKind.Season, "B", season = 3),
                item("a1", ItemKind.Season, "A", season = 1),
            )
        assertEquals(listOf("b4", "a2"), latestSeasonOfEachShow(seasons).map { it.id })
    }

    @Test
    fun recentlyAddedMixesFilmsAndOneEpisodeOfEachShowLastAddedFirst() {
        val films =
            listOf(
                item("film2", ItemKind.Film, null) to "2026-03-05T10:00:00.0000000Z",
                item("film1", ItemKind.Film, null) to "2026-01-01T10:00:00.0000000Z",
            )
        val episodes =
            listOf(
                item("a2", ItemKind.Episode, "A") to "2026-03-07T10:00:00.0000000Z",
                item("a1", ItemKind.Episode, "A") to "2026-03-07T09:00:00.0000000Z",
                item("b1", ItemKind.Episode, "B") to "2026-02-01T10:00:00.0000000Z",
            )
        assertEquals(
            listOf("a2", "film2", "b1", "film1"),
            lastAddedFirst(films, episodes).map { it.id },
        )
    }
}

class LetterStartsTest {
    @Test
    fun lettersFollowTheServersComparison() {
        // Unsorted on purpose: the index only counts names before the letter.
        val starts =
            letterStarts(listOf("300", "#chef", "Alien", "abyss", "matrix", "Zodiac", "élite"))
                .associateBy { it.letter }
        assertEquals(dev.naison.crossfin.core.LetterStart('#', 0, true), starts['#'])
        assertEquals(2, starts['A']!!.index)
        assertEquals(true, starts['A']!!.hasTitles)
        assertEquals(false, starts['B']!!.hasTitles)
        assertEquals(4, starts['M']!!.index)
        assertEquals(5, starts['N']!!.index)
        assertEquals(false, starts['N']!!.hasTitles)
        // Upper case counts as lower case; an accented first letter sorts after z, under Z.
        assertEquals(5, starts['Z']!!.index)
        assertEquals(true, starts['Z']!!.hasTitles)
        assertEquals(27, starts.size)
    }

    @Test
    fun emptyLibrary() {
        assertEquals(List(27) { false }, letterStarts(emptyList()).map { it.hasTitles })
    }
}
