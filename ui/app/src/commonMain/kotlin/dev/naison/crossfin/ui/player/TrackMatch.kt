package dev.naison.crossfin.ui.player

/**
 * Which of [tracks] (the player's tracks of one type in the file) is the server's stream number
 * [ordinal] of [count] (the server's streams of that type in the file, in order). By order when the
 * player shows as many tracks as the server lists; else the one track that [matches], since a
 * player skips tracks it cannot read and can add some (the captions inside the video). Null when
 * none or several match: better a failed change than a wrong track.
 */
internal fun <T> matchTrack(
    ordinal: Int,
    count: Int,
    tracks: List<T>,
    matches: (T) -> Boolean,
): Int? {
    if (ordinal < 0) return null
    if (tracks.size == count) return ordinal
    return tracks.indices.filter { matches(tracks[it]) }.singleOrNull()
}
