package dev.naison.crossfin.ui

/**
 * Counts the changes of watch state made in the app: a playback that stopped, a watched mark. A
 * screen shown again asks the server again only when the count moved since it last asked.
 */
object WatchChanges {
    var count = 0
        private set

    fun add() {
        count++
    }
}
