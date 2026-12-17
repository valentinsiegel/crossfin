package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Item
import kotlin.time.Instant

private val Item.episodeOrder get() = (seasonNumber ?: 0) * 100_000 + (episodeNumber ?: 0)

/**
 * The owner's "Continue watching" rule: films and episodes in progress plus the next episode of each show, one
 * entry per show (its most recent activity wins), most recently played first.
 *
 * [resume]: items in progress, each with its own last played date. [nextUp]: the server's next episodes, normal
 * and rewatch ones, so up to two per show, without dates. [played]: recently played episodes, most recent first,
 * which give each show's last played episode and date.
 */
internal fun continueWatching(resume: List<Item>, nextUp: List<Item>, played: List<Item>): List<Item> {
    val lastPlayed = played.filter { it.seriesId != null && it.watch.lastPlayed != null }
        .groupBy { it.seriesId }
        .mapValues { (_, episodes) -> episodes.maxBy { it.watch.lastPlayed!! } }

    val entries = resume.map { it to it.watch.lastPlayed }.toMutableList()
    nextUp.groupBy { it.seriesId }.forEach { (seriesId, candidates) ->
        val last = lastPlayed[seriesId]
        if (last == null) {
            // The show's last play is older than [played] covers: keep the server's first candidate, undated.
            entries += candidates.first() to null
        } else {
            // The episode right after the last played one, whether marked played (rewatch) or not.
            candidates.filter { it.episodeOrder > last.episodeOrder }.minByOrNull { it.episodeOrder }
                ?.let { entries += it to last.watch.lastPlayed }
        }
    }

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
    return result.sortedWith(compareByDescending(nullsFirst()) { it.second }).map { it.first }
}

private fun newer(a: Instant?, b: Instant?) = a != null && (b == null || a > b)
