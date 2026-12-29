package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.ChangesRepository
import dev.naison.crossfin.core.log
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlin.math.pow
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException

/**
 * The server's WebSocket messages. The server groups them: "LibraryChanged" at most every 30 s by
 * default (LibraryUpdateDuration), "UserDataChanged" every 0.5 s and never for the progress of a
 * playback (12.4, LibraryChangedNotifier, UserDataChangeNotifier).
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinChanges(connection: Connection, coroutines: AppCoroutines) :
    ChangesRepository {
    @OptIn(ExperimentalCoroutinesApi::class)
    override val changes: Flow<Unit> =
        connection.current
            .flatMapLatest { signed -> signed?.api?.changes() ?: emptyFlow() }
            .flowOn(coroutines.io)

    /**
     * One value for each message that tells a change, and for each connection that comes after a
     * lost one: what changed meanwhile is not known. Connects again by itself, as the Jellyfin SDK
     * did (1.9.4, DefaultSocketApi): after 1 s, then 1.5 times longer after each failure, up to 5
     * minutes.
     */
    private fun Api.changes(): Flow<Unit> = flow {
        var failures = 0
        while (true) {
            try {
                socket {
                    var keepAlive: Job? = null
                    for (frame in incoming) {
                        val text = (frame as? Frame.Text)?.readText() ?: continue
                        // The server speaks first ("ForceKeepAlive"): with a message, the
                        // connection works.
                        if (failures > 0) {
                            failures = 0
                            emit(Unit)
                        }
                        when (read<SocketMessage>(text)?.messageType) {
                            "LibraryChanged",
                            "UserDataChanged" -> emit(Unit)
                            // The server closes a WebSocket that sent nothing for this time: a
                            // message at once, then one at each half of it, as the SDK.
                            "ForceKeepAlive" -> {
                                val silence = read<ForceKeepAlive>(text)?.data?.seconds ?: continue
                                keepAlive?.cancel()
                                keepAlive = launch {
                                    while (true) {
                                        send(KEEP_ALIVE)
                                        delay(silence / 2)
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Its message can hold the address.
                log("server changes: connection lost (${e::class.simpleName})")
            }
            failures++
            delay((RETRY_MIN * RETRY_FACTOR.pow(failures - 1)).coerceAtMost(RETRY_MAX))
        }
    }

    private inline fun <reified T> read(message: String): T? =
        try {
            JSON.decodeFromString<T>(message)
        } catch (_: SerializationException) {
            null
        }

    private companion object {
        const val KEEP_ALIVE = """{"MessageType":"KeepAlive"}"""
        val RETRY_MIN = 1.seconds
        val RETRY_MAX = 5.minutes
        const val RETRY_FACTOR = 1.5
    }
}
