package dev.naison.crossfin.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.naison.crossfin.core.ChangesRepository
import dev.naison.crossfin.ui.design.mainDelay
import dev.zacsweers.metro.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.update

/**
 * Counts the changes the server announces. A screen shown asks the server again when the count
 * moved: [OnServerChange].
 */
@Inject
internal class ServerChanges(private val repository: ChangesRepository) : ViewModel() {
    private val _count = MutableStateFlow(0)
    val count: StateFlow<Int> = _count.asStateFlow()
    private var followed = false

    /**
     * Follows the server until cancelled. Followed again (the app comes back in front), it counts
     * one change: what the server announced meanwhile is unknown. Changes less than [PAUSE] apart
     * count as one.
     */
    suspend fun follow() {
        if (followed) _count.update { it + 1 }
        followed = true
        repository.changes.conflate().collect {
            _count.update { it + 1 }
            mainDelay(PAUSE.inWholeMilliseconds)
        }
    }

    private companion object {
        val PAUSE = 1.seconds
    }
}

/**
 * The [ServerChanges.count] a screen has asked the server for; kept with the screen's view model.
 */
private class SeenChanges(var count: Int) : ViewModel()

/**
 * Calls [refresh] for the changes since the screen was opened or last refreshed: at once on screen,
 * else when it shows again.
 */
@Composable
internal fun OnServerChange(changes: ServerChanges, refresh: () -> Unit) {
    val seen = viewModel { SeenChanges(changes.count.value) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(seen, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            changes.count.collect {
                if (it == seen.count) return@collect
                seen.count = it
                refresh()
            }
        }
    }
}
