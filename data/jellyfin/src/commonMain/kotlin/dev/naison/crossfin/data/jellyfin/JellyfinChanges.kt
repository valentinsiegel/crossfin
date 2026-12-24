package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.ChangesRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import org.jellyfin.sdk.api.sockets.SocketApi
import org.jellyfin.sdk.api.sockets.SocketApiState
import org.jellyfin.sdk.api.sockets.subscribe
import org.jellyfin.sdk.model.api.LibraryChangedMessage
import org.jellyfin.sdk.model.api.UserDataChangedMessage

/**
 * The server's WebSocket messages. The server groups them: "LibraryChanged" at most every 30 s by
 * default (LibraryUpdateDuration), "UserDataChanged" every 0.5 s and never for the progress of a
 * playback (12.4, LibraryChangedNotifier, UserDataChangeNotifier). The SDK connects again by itself
 * after a failure.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinChanges(connection: Connection) : ChangesRepository {
    @OptIn(ExperimentalCoroutinesApi::class)
    override val changes: Flow<Unit> =
        connection.current.flatMapLatest { signed ->
            val socket = signed?.api?.webSocket ?: return@flatMapLatest emptyFlow()
            merge(
                socket.subscribe<LibraryChangedMessage>().map {},
                socket.subscribe<UserDataChangedMessage>().map {},
                socket.reconnections(),
            )
        }

    private fun SocketApi.reconnections(): Flow<Unit> = flow {
        var lost = false
        state.collect { state ->
            if (state is SocketApiState.Disconnected && state.error != null) lost = true
            if (state == SocketApiState.Connected && lost) {
                lost = false
                emit(Unit)
            }
        }
    }
}
