package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Item
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * The "Continue watching" rule: films and episodes in progress plus, for each show of [nextUp], the
 * episode to play after its most recently played one; one entry per show (its most recent activity
 * wins), most recently played first.
 *
 * [resume]: items in progress, each with its own last played date. [nextUp]: the server's next
 * episodes, normal and rewatch ones, so up to two per show, without dates; they say which shows
 * have an entry. [played]: recently played episodes, which give each show's last played episode and
 * date; [lastPlayed] asks it for a show they do not cover.
 *
 * A show goes on with the episode right after its last played one in episode order, watched or not.
 * The server's rewatch candidate is the next watched one, so it skips an episode not watched
 * (NextUpService, 12.4): a candidate is kept only when its number follows in the same season;
 * otherwise [episodesFrom] asks the show's episodes in order from the last played one. Those
 * requests go together.
 */
internal suspend fun continueWatching(
    resume: List<Item>,
    nextUp: List<Item>,
    played: List<Item>,
    lastPlayed: suspend (seriesId: String) -> Item?,
    episodesFrom: suspend (seriesId: String, episodeId: String, limit: Int) -> List<Item>,
): List<Item> = coroutineScope {
    val known =
        played
            .filter { it.seriesId != null && it.watch.lastPlayed != null }
            .groupBy { it.seriesId }
            .mapValues { (_, episodes) -> episodes.maxBy { it.watch.lastPlayed!! } }

    val next =
        nextUp
            .groupBy { it.seriesId }
            .map { (seriesId, candidates) ->
                async {
                    val last =
                        known[seriesId]
                            ?: seriesId
                                ?.let { lastPlayed(it) }
                                ?.takeIf { it.watch.lastPlayed != null }
                    val number = last?.episodeNumber
                    val episode =
                        when {
                            // No play date for the show: the server's first candidate, undated.
                            seriesId == null || last == null -> candidates.first()
                            // In progress: it is in [resume].
                            last.watch.position > Duration.ZERO -> null
                            // Stopped in its first minutes, where the server keeps no position
                            // (UserDataManager.UpdatePlayState,
                            // 12.4): the same episode again.
                            !last.watch.played ->
                                candidates.find { it.id == last.id }
                                    ?: episodesFrom(seriesId, last.id, 1).firstOrNull()
                            else ->
                                candidates.find {
                                    number != null &&
                                        it.seasonNumber == last.seasonNumber &&
                                        it.episodeNumber == number + 1
                                }
                                    // Nothing after the show's last episode.
                                    ?: episodesFrom(seriesId, last.id, 2).getOrNull(1)
                        }
                    episode?.let { it to last?.watch?.lastPlayed }
                }
            }
            .awaitAll()
            .filterNotNull()
    val entries = resume.map { it to it.watch.lastPlayed } + next

    // One entry per show; on equal dates the episode in progress (listed first) wins.
    val perShow = mutableMapOf<String, Pair<Item, Instant?>>()
    val result = mutableListOf<Pair<Item, Instant?>>()
    for (entry in entries) {
        val seriesId = entry.first.seriesId
        if (seriesId == null) {
            result += entry
            continue
        }
        val kept = perShow[seriesId]
        if (kept == null || newer(entry.second, kept.second)) perShow[seriesId] = entry
    }
    result += perShow.values
    result.sortedWith(compareByDescending(nullsFirst()) { it.second }).map { it.first }
}

private fun newer(a: Instant?, b: Instant?) = a != null && (b == null || a > b)
