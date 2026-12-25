package dev.naison.crossfin.ui

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Counts the changes of watch state made in the app: a playback that stopped, a watched mark. A
 * screen shown again asks the server again only when the count moved since it last asked. One for
 * the app; read and changed on the main thread.
 */
@SingleIn(AppScope::class)
@Inject
class WatchChanges {
    var count = 0
        private set

    fun add() {
        count++
    }
}
