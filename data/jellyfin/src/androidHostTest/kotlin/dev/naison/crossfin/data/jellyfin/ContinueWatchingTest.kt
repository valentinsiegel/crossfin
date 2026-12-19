package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.WatchState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class ContinueWatchingTest {
    private fun at(day: Int) = Instant.parse("2026-12-${day.toString().padStart(2, '0')}T20:00:00Z")

    private fun film(id: String, playedOn: Int) = item(id, ItemKind.Movie, null, null, null, 10.minutes, at(playedOn))

    private fun episode(id: String, show: String, season: Int, number: Int, position: Duration = Duration.ZERO, playedOn: Int? = null) =
        item(id, ItemKind.Episode, show, season, number, position, playedOn?.let(::at))

    private fun item(id: String, kind: ItemKind, show: String?, season: Int?, number: Int?, position: Duration, lastPlayed: Instant?) = Item(
        id = id, kind = kind, name = id, year = null, runtime = null, seriesId = show, seriesName = show,
        seasonNumber = season, episodeNumber = number,
        watch = WatchState(played = false, position = position, unplayedCount = null, lastPlayed = lastPlayed),
        primaryImage = null, thumbImage = null, backdropImage = null,
    )

    @Test
    fun oneListSortedByLastPlay() {
        val result = continueWatching(
            resume = listOf(film("film", playedOn = 10), episode("a5", "A", 1, 5, 3.minutes, playedOn = 12)),
            nextUp = listOf(episode("b3", "B", 2, 3)),
            played = listOf(episode("b2", "B", 2, 2, playedOn = 11)),
        )
        assertEquals(listOf("a5", "b3", "film"), result.map { it.id })
    }

    @Test
    fun rewatchPicksTheEpisodeAfterTheLastPlayed() {
        // Show A: normal next up S3E1 (never watched), rewatch next up S2E13 (watched) after S2E12 played last.
        val result = continueWatching(
            resume = emptyList(),
            nextUp = listOf(episode("s3e1", "A", 3, 1), episode("s2e13", "A", 2, 13)),
            played = listOf(episode("s2e12", "A", 2, 12, playedOn = 15), episode("s2e24", "A", 2, 24, playedOn = 1)),
        )
        assertEquals(listOf("s2e13"), result.map { it.id })
    }

    @Test
    fun mostRecentActivityWinsPerShow() {
        // S1E4 was left in progress, then S1E6 was finished later: S1E7 wins.
        val later = continueWatching(
            resume = listOf(episode("e4", "A", 1, 4, 5.minutes, playedOn = 2)),
            nextUp = listOf(episode("e7", "A", 1, 7)),
            played = listOf(episode("e6", "A", 1, 6, playedOn = 3)),
        )
        assertEquals(listOf("e7"), later.map { it.id })

        // The episode in progress is the last played one: it wins over the next episode.
        val inProgress = continueWatching(
            resume = listOf(episode("e5", "A", 1, 5, 5.minutes, playedOn = 4)),
            nextUp = listOf(episode("e7", "A", 1, 7)),
            played = listOf(episode("e5", "A", 1, 5, 5.minutes, playedOn = 4), episode("e6", "A", 1, 6, playedOn = 3)),
        )
        assertEquals(listOf("e5"), inProgress.map { it.id })
    }

    @Test
    fun showsWithoutKnownDateComeLastAndNothingAfterTheFinale() {
        val result = continueWatching(
            resume = listOf(film("film", playedOn = 1)),
            // C: last play outside the window; D: the last played episode is the finale.
            nextUp = listOf(episode("c2", "C", 1, 2), episode("d1", "D", 1, 1)),
            played = listOf(episode("d10", "D", 1, 10, playedOn = 5)),
        )
        assertEquals(listOf("film", "c2"), result.map { it.id })
    }
}

class LatestWatchTest {
    private fun item(id: String, kind: ItemKind, show: String?) = Item(
        id = id, kind = kind, name = id, year = null, runtime = null, seriesId = show, seriesName = show,
        seasonNumber = null, episodeNumber = null,
        watch = WatchState(played = false, position = Duration.ZERO, unplayedCount = null, lastPlayed = null),
        primaryImage = null, thumbImage = null, backdropImage = null,
    )

    @Test
    fun episodeAndSeasonEntriesTakeTheirShowsWatchState() {
        val showA = WatchState(played = false, position = Duration.ZERO, unplayedCount = 6, lastPlayed = null)
        val showB = WatchState(played = true, position = Duration.ZERO, unplayedCount = 0, lastPlayed = null)
        val latest = listOf(
            item("ep", ItemKind.Episode, "A"),
            item("season", ItemKind.Season, "B"),
            item("series", ItemKind.Series, null),
            item("film", ItemKind.Movie, null),
        )
        val added = kotlin.time.Instant.fromEpochSeconds(1_000)
        val shows = mapOf("A" to item("A", ItemKind.Series, null).copy(watch = showA, dateAdded = added), "B" to item("B", ItemKind.Series, null).copy(watch = showB))
        val result = withShowWatch(latest, shows)
        assertEquals(listOf(showA, showB, latest[2].watch, latest[3].watch), result.map { it.watch })
        assertEquals(listOf(added, null, null, null), result.map { it.dateAdded })
    }

    @Test
    fun withoutTheirShowEntriesHaveNoDateAdded() {
        val episode = item("ep", ItemKind.Episode, "A").copy(dateAdded = kotlin.time.Instant.fromEpochSeconds(1_000))
        val result = withShowWatch(listOf(episode), emptyMap()).single()
        assertEquals(episode.watch, result.watch)
        assertEquals(null, result.dateAdded)
    }
}

class LetterStartsTest {
    @Test
    fun lettersFollowTheServersComparison() {
        // Unsorted on purpose: the index only counts names before the letter.
        val starts = letterStarts(listOf("300", "#chef", "Alien", "abyss", "matrix", "Zodiac", "élite")).associateBy { it.letter }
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
