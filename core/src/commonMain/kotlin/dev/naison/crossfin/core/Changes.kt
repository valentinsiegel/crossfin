package dev.naison.crossfin.core

import kotlinx.coroutines.flow.Flow

interface ChangesRepository {
    /**
     * Emits each time the current account's server announces a change: titles added, updated or
     * removed, a watch state changed, on any device. Also once the connection is back after it was
     * lost, as what was announced meanwhile is unknown. Connected only while collected; never
     * fails.
     */
    val changes: Flow<Unit>
}
