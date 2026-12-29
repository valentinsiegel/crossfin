package dev.naison.crossfin.data.jellyfin

import androidx.datastore.core.IOException
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.ConnectResult
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.LanguageSettings
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.QuickConnectState
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.TrackOverride
import dev.naison.crossfin.core.User
import dev.naison.crossfin.core.log
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.SingleIn
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException

/**
 * Looks for Jellyfin servers on the local network. The platform's: the search is a UDP broadcast.
 */
internal fun interface ServerSearch {
    /** Each server found, once; ends after a short time. */
    fun servers(): Flow<Server>
}

/** The server of an answer to the search, or null when the answer is not one of a server. */
internal fun serverOf(answer: String): Server? =
    try {
        JSON.decodeFromString<ServerDiscoveryInfo>(answer).let {
            Server(id = it.id, name = it.name, address = it.address)
        }
    } catch (_: SerializationException) {
        null
    }

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinAccounts(
    private val http: Http,
    private val search: ServerSearch,
    private val connection: Connection,
) : AccountRepository {
    private val store = connection.store

    override val currentAccount: StateFlow<Account?> = connection.account

    override val savedAccounts: Flow<List<Account>> =
        store.accounts
            .map { list -> list.map { it.toAccount() } }
            // A file that cannot be read counts as no account.
            .catch { if (it is IOException) emit(emptyList()) else throw it }

    // A failure of the search ends it with what was found.
    override fun findServers(): Flow<Server> =
        search.servers().catch { log("server search ended", it) }

    override suspend fun connect(address: String): ConnectResult {
        val candidates = addressCandidates(address)
        val found = connection.call { http.bestServer(candidates) }
        return when (found) {
            is Outcome.Success -> found.value?.let { ConnectResult.Found(it) }
            is Outcome.Failure -> null
        } ?: ConnectResult.NotFound(candidates)
    }

    override suspend fun publicUsers(server: Server): Outcome<List<User>> = connection.call {
        connection.api(server.address).publicUsers().map {
            User(id = it.id, name = it.name.orEmpty())
        }
    }

    override suspend fun signIn(
        server: Server,
        userName: String,
        password: Secret,
    ): Outcome<Account> = connection.call {
        save(server, connection.api(server.address).authenticateUserByName(userName, password))
    }

    override suspend fun isQuickConnectEnabled(server: Server): Outcome<Boolean> = connection.call {
        connection.api(server.address).quickConnectEnabled()
    }

    override fun quickConnect(server: Server): Flow<QuickConnectState> = flow {
        val api =
            when (val client = connection.call { connection.api(server.address) }) {
                is Outcome.Success -> client.value
                is Outcome.Failure -> return@flow emit(QuickConnectState.Failed(null, client.error))
            }
        var request =
            when (val started = connection.call { api.initiateQuickConnect() }) {
                is Outcome.Success -> started.value
                is Outcome.Failure ->
                    return@flow emit(QuickConnectState.Failed(null, started.error))
            }
        val code = request.code
        emit(QuickConnectState.Waiting(code))
        while (!request.authenticated) {
            delay(QUICK_CONNECT_POLL_INTERVAL)
            request =
                when (val polled = connection.call { api.quickConnectState(request.secret) }) {
                    is Outcome.Success -> polled.value
                    is Outcome.Failure ->
                        return@flow emit(
                            // The server answers 404 for a secret it does not know, or no longer
                            // knows after 10 minutes.
                            if (polled.error == DataError.NotFound) QuickConnectState.Expired(code)
                            else QuickConnectState.Failed(code, polled.error),
                        )
                }
        }
        emit(QuickConnectState.Accepted(code))
        val secret = request.secret
        when (
            val signed = connection.call {
                save(server, api.authenticateWithQuickConnect(secret))
            }
        ) {
            is Outcome.Success -> emit(QuickConnectState.SignedIn(signed.value))
            is Outcome.Failure -> emit(QuickConnectState.Failed(code, signed.error))
        }
    }

    override suspend fun lastAccount(): Account? =
        when (val last = connection.call { store.last() }) {
            is Outcome.Success -> last.value?.toAccount()
            // A file that cannot be read counts as no account.
            is Outcome.Failure -> null
        }

    override suspend fun open(account: Account): Outcome<Unit> {
        val stored =
            when (
                val read = connection.call {
                    store.accounts.first().firstOrNull { it.isSameAs(account) }
                }
            ) {
                is Outcome.Success -> read.value ?: return Outcome.Failure(DataError.Unauthorized)
                is Outcome.Failure -> return read
            }
        return connection.call {
            connection.api(stored.address, stored.token).currentUser()
            connection.signIn(stored)
            store.setLast(stored)
        }
    }

    override suspend fun serverVersion(): Outcome<String> = connection.withUser {
        api.publicSystemInfo().version ?: unusable("no version")
    }

    override suspend fun languages(): Outcome<LanguageSettings> = connection.withUser {
        val config = api.currentUser().configuration ?: unusable("no configuration")
        LanguageSettings(
            audio = config.audioLanguagePreference?.takeIf { it.isNotBlank() },
            subtitles = config.subtitleLanguagePreference?.takeIf { it.isNotBlank() },
        )
    }

    private val languageChanges = Mutex()

    // The server takes the whole configuration: the one it has now, with these two fields changed.
    // One change at a time, so that a change does not send back a configuration read before the
    // previous one was saved.
    override suspend fun setLanguages(languages: LanguageSettings): Outcome<Unit> =
        languageChanges.withLock {
            connection.withUser {
                val config = api.currentUser().configuration ?: unusable("no configuration")
                api.updateUserConfiguration(
                    userId,
                    config.copy(
                        audioLanguagePreference = languages.audio.orEmpty(),
                        subtitleLanguagePreference = languages.subtitles.orEmpty(),
                    ),
                )
            }
        }

    override suspend fun trackOverride(id: String): TrackOverride =
        connection.current.value?.let { store.trackOverride(it.account, id) } ?: TrackOverride()

    override suspend fun changeTrackOverride(
        id: String,
        change: (TrackOverride) -> TrackOverride,
    ): Outcome<Unit> = connection.withUser { store.changeTrackOverride(account, id, change) }

    override suspend fun signOut(): Outcome<Unit> {
        val current = connection.current.value ?: return Outcome.Success(Unit)
        val ended = connection.call { current.api.reportSessionEnded() }
        // 401: the server had already ended this sign in.
        if (ended is Outcome.Failure && ended.error != DataError.Unauthorized) return ended
        return connection.call {
            store.remove(current.account)
            connection.signOut()
        }
    }

    private suspend fun save(server: Server, result: AuthenticationResult): Account {
        val user = result.user ?: unusable("no user")
        val stored =
            StoredAccount(
                serverId = server.id,
                serverName = server.name,
                address = server.address,
                userId = user.id,
                userName = user.name.orEmpty(),
                token = result.accessToken ?: unusable("no token"),
            )
        store.save(stored)
        connection.signIn(stored)
        return stored.toAccount()
    }

    private companion object {
        // Same interval as jellyfin-androidtv.
        val QUICK_CONNECT_POLL_INTERVAL = 5.seconds
    }
}
