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

    private fun film(id: String, playedOn: Int) =
        item(id, ItemKind.Movie, null, null, null, 10.minutes, at(playedOn), played = false)

    /**
     * [playedOn] without a [position] is an episode finished that day, unless [played] says
     * otherwise.
     */
    private fun episode(
        id: String,
        show: String,
        season: Int,
        number: Int,
        position: Duration = Duration.ZERO,
        playedOn: Int? = null,
        played: Boolean = playedOn != null && position == Duration.ZERO,
    ) = item(id, ItemKind.Episode, show, season, number, position, playedOn?.let(::at), played)

    private fun item(
        id: String,
        kind: ItemKind,
        show: String?,
        season: Int?,
        number: Int?,
        position: Duration,
        lastPlayed: Instant?,
        played: Boolean,
    ) =
        Item(
            id = id,
            kind = kind,
            name = id,
            year = null,
            runtime = null,
            seriesId = show,
            seriesName = show,
            seasonNumber = season,
            episodeNumber = number,
            watch =
                WatchState(
                    played = played,
                    position = position,
                    unplayedCount = null,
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
     * [played] lacks.
     */
    private fun row(
        resume: List<Item> = emptyList(),
        nextUp: List<Item>,
        played: List<Item>,
        order: List<Item> = emptyList(),
        outside: List<Item> = emptyList(),
    ) = runBlocking {
        continueWatching(
                resume,
                nextUp,
                played,
                lastPlayed = { show ->
                    asked += "last $show"
                    outside.firstOrNull { it.seriesId == show }
                },
                episodesFrom = { show, episode, limit ->
                    asked += "from $episode"
                    order.filter { it.seriesId == show }.dropWhile { it.id != episode }.take(limit)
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
                        film("film", playedOn = 10),
                        episode("a5", "A", 1, 5, 3.minutes, playedOn = 12),
                    ),
                nextUp = listOf(episode("a6", "A", 1, 6), episode("b3", "B", 2, 3)),
                played =
                    listOf(
                        episode("a5", "A", 1, 5, 3.minutes, playedOn = 12),
                        episode("b2", "B", 2, 2, playedOn = 11),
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
                played =
                    listOf(
                        episode("s2e12", "A", 2, 12, playedOn = 15),
                        episode("s2e24", "A", 2, 24, playedOn = 1),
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
                played = listOf(episode("e3", "A", 1, 3, playedOn = 15)),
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
                played = listOf(episode("s1e13", "A", 1, 13, playedOn = 15)),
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
                played = listOf(episode("e4", "A", 1, 4, playedOn = 15, played = false)),
            )
        assertEquals(listOf("e4"), candidate)
        assertEquals(emptyList(), asked)
        val fromTheOrder =
            row(
                nextUp = listOf(episode("e6", "A", 1, 6)),
                played = listOf(episode("e4", "A", 1, 4, playedOn = 15, played = false)),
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
                resume = listOf(episode("e4", "A", 1, 4, 5.minutes, playedOn = 2)),
                nextUp = listOf(episode("e7", "A", 1, 7)),
                played = listOf(episode("e6", "A", 1, 6, playedOn = 3)),
            )
        assertEquals(listOf("e7"), later)

        // The episode in progress is the last played one: it wins over the next episode.
        val inProgress =
            row(
                resume = listOf(episode("e5", "A", 1, 5, 5.minutes, playedOn = 4)),
                nextUp = listOf(episode("e7", "A", 1, 7)),
                played =
                    listOf(
                        episode("e5", "A", 1, 5, 5.minutes, playedOn = 4),
                        episode("e6", "A", 1, 6, playedOn = 3),
                    ),
            )
        assertEquals(listOf("e5"), inProgress)
        assertEquals(emptyList(), asked)
    }

    @Test
    fun aShowOutsideTheRecentlyPlayedIsAsked() {
        val result =
            row(
                resume = listOf(film("film", playedOn = 10)),
                // C: last played on day 1, before what [played] covers. B: played on day 12.
                nextUp = listOf(episode("b3", "B", 2, 3), episode("c9", "C", 1, 9)),
                played = listOf(episode("b2", "B", 2, 2, playedOn = 12)),
                outside = listOf(episode("c2", "C", 1, 2, playedOn = 1)),
                order = listOf(episode("c2", "C", 1, 2), episode("c3", "C", 1, 3)),
            )
        assertEquals(listOf("b3", "film", "c3"), result)
        assertEquals(listOf("last C", "from c2"), asked)
    }

    @Test
    fun showsWithoutPlayDateComeLastAndNothingAfterTheFinale() {
        val result =
            row(
                resume = listOf(film("film", playedOn = 1)),
                // C: no play date on the server; D: the last played episode is the finale.
                nextUp = listOf(episode("c2", "C", 1, 2), episode("d1", "D", 1, 1)),
                played = listOf(episode("d10", "D", 1, 10, playedOn = 5)),
                order = listOf(episode("d10", "D", 1, 10)),
            )
        assertEquals(listOf("film", "c2"), result)
    }
}

class LatestWatchTest {
    private fun item(id: String, kind: ItemKind, show: String?) =
        Item(
            id = id,
            kind = kind,
            name = id,
            year = null,
            runtime = null,
            seriesId = show,
            seriesName = show,
            seasonNumber = null,
            episodeNumber = null,
            watch =
                WatchState(
                    played = false,
                    position = Duration.ZERO,
                    unplayedCount = null,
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
                played = false,
                position = Duration.ZERO,
                unplayedCount = 6,
                lastPlayed = null,
            )
        val showB =
            WatchState(
                played = true,
                position = Duration.ZERO,
                unplayedCount = 0,
                lastPlayed = null,
            )
        val latest =
            listOf(
                item("ep", ItemKind.Episode, "A"),
                item("season", ItemKind.Season, "B"),
                item("series", ItemKind.Series, null),
                item("film", ItemKind.Movie, null),
            )
        val result = withShowWatch(latest, mapOf("A" to showA, "B" to showB))
        assertEquals(
            listOf(showA, showB, latest[2].watch, latest[3].watch),
            result.map { it.watch },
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
