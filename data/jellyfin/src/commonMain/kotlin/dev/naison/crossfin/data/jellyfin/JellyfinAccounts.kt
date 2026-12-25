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
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.extensions.authenticateUserByName
import org.jellyfin.sdk.api.client.extensions.authenticateWithQuickConnect
import org.jellyfin.sdk.api.client.extensions.authenticationApi
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.api.client.extensions.systemApi
import org.jellyfin.sdk.api.client.extensions.userApi
import org.jellyfin.sdk.discovery.RecommendedServerInfoScore
import org.jellyfin.sdk.model.api.AuthenticationResult

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
internal class JellyfinAccounts(
    private val jellyfin: Jellyfin,
    private val connection: Connection,
) : AccountRepository {
    private val store = connection.store

    override val currentAccount: StateFlow<Account?> = connection.account

    override val savedAccounts: Flow<List<Account>> =
        store.accounts
            .map { list -> list.map { it.toAccount() } }
            // A file that cannot be read counts as no account.
            .catch { if (it is IOException) emit(emptyList()) else throw it }

    // The SDK opens its UDP socket outside any try: a failure ends the search with what was found.
    override fun findServers(): Flow<Server> =
        jellyfin.discovery
            .discoverLocalServers()
            .map { Server(id = it.id, name = it.name, address = it.address) }
            .catch { log("server search ended", it) }

    override suspend fun connect(address: String): ConnectResult {
        val candidates = jellyfin.discovery.getAddressCandidates(address.trim()).toList()
        // Results keep the order of the candidates; the SDK recommends the first GREAT, else the
        // first GOOD.
        val found = connection.call {
            val results = jellyfin.discovery.getRecommendedServers(candidates)
            val best =
                results.firstOrNull { it.score == RecommendedServerInfoScore.GREAT }
                    ?: results.firstOrNull { it.score == RecommendedServerInfoScore.GOOD }
            val info = best?.systemInfo?.getOrNull()
            val id = info?.id
            if (best == null || id == null) null
            else Server(id = id, name = info.serverName.orEmpty(), address = best.address)
        }
        return when (found) {
            is Outcome.Success -> found.value?.let { ConnectResult.Found(it) }
            is Outcome.Failure -> null
        } ?: ConnectResult.NotFound(candidates)
    }

    override suspend fun publicUsers(server: Server): Outcome<List<User>> = connection.call {
        connection.api(server.address).userApi.getPublicUsers().content.map {
            User(id = it.id.toString(), name = it.name.orEmpty())
        }
    }

    override suspend fun signIn(
        server: Server,
        userName: String,
        password: Secret,
    ): Outcome<Account> = connection.call {
        val result =
            connection
                .api(server.address)
                .authenticationApi
                .authenticateUserByName(userName, password.reveal())
                .content
        save(server, result)
    }

    override suspend fun isQuickConnectEnabled(server: Server): Outcome<Boolean> = connection.call {
        connection.api(server.address).authenticationApi.getQuickConnectEnabled().content
    }

    override fun quickConnect(server: Server): Flow<QuickConnectState> = flow {
        val api =
            when (
                val client = connection.call { connection.api(server.address).authenticationApi }
            ) {
                is Outcome.Success -> client.value
                is Outcome.Failure -> return@flow emit(QuickConnectState.Failed(null, client.error))
            }
        var request =
            when (val started = connection.call { api.initiateQuickConnect().content }) {
                is Outcome.Success -> started.value
                is Outcome.Failure ->
                    return@flow emit(QuickConnectState.Failed(null, started.error))
            }
        val code = request.code
        emit(QuickConnectState.Waiting(code))
        while (!request.authenticated) {
            delay(QUICK_CONNECT_POLL_INTERVAL)
            request =
                when (
                    val polled = connection.call {
                        api.getQuickConnectState(request.secret).content
                    }
                ) {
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
                save(server, api.authenticateWithQuickConnect(secret).content)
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
            connection.api(stored.address, stored.token).userApi.getCurrentUser()
            connection.signIn(stored)
            store.setLast(stored)
        }
    }

    override suspend fun serverVersion(): Outcome<String> = connection.withUser {
        api.systemApi.getPublicSystemInfo().content.version ?: unusable("no version")
    }

    override suspend fun languages(): Outcome<LanguageSettings> = connection.withUser {
        val config =
            api.userApi.getCurrentUser().content.configuration ?: unusable("no configuration")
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
                val config =
                    api.userApi.getCurrentUser().content.configuration
                        ?: unusable("no configuration")
                api.userApi.updateUserConfiguration(
                    userId,
                    config.copy(
                        audioLanguagePreference = languages.audio.orEmpty(),
                        subtitleLanguagePreference = languages.subtitles.orEmpty(),
                    ),
                )
                Unit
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
        val ended = connection.call { current.api.sessionApi.reportSessionEnded() }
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
                userId = user.id.toString(),
                userName = user.name.orEmpty(),
                token = Secret(result.accessToken ?: unusable("no token")),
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
