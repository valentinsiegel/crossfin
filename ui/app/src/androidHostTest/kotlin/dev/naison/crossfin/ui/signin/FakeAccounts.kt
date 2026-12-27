package dev.naison.crossfin.ui.signin

import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.ConnectResult
import dev.naison.crossfin.core.LanguageSettings
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.QuickConnectState
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.TrackOverride
import dev.naison.crossfin.core.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

/**
 * [AccountRepository] for view model tests. Each answer is set by the test; a [CompletableDeferred]
 * answer keeps the call waiting, and [cancelled] counts the calls stopped while waiting.
 */
class FakeAccounts : AccountRepository {
    var connectAnswer = CompletableDeferred<ConnectResult>()
    var usersAnswer: Outcome<List<User>> = Outcome.Success(emptyList())

    /** The public users wait for it. */
    var usersGate = CompletableDeferred(Unit)
    var signInAnswer = CompletableDeferred<Outcome<Account>>()
    var quickConnectEnabled: Outcome<Boolean> = Outcome.Success(true)
    var quickConnectFlows = ArrayDeque<Flow<QuickConnectState>>()
    var last: Account? = null
    var openAnswer: Outcome<Unit> = Outcome.Success(Unit)
    val opened = mutableListOf<Account>()
    var cancelled = 0
    val signIns = mutableListOf<Triple<Server, String, Secret>>()

    override val currentAccount = MutableStateFlow<Account?>(null)
    var saved: List<Account> = emptyList()
    override val savedAccounts: Flow<List<Account>>
        get() = flowOf(saved)

    /** One flow per search, in order; no flow left: nothing found. */
    var searches = ArrayDeque<Flow<Server>>()

    override fun findServers(): Flow<Server> = searches.removeFirstOrNull() ?: emptyFlow()

    override suspend fun connect(address: String): ConnectResult = waitFor(connectAnswer)

    override suspend fun publicUsers(server: Server): Outcome<List<User>> {
        usersGate.await()
        return usersAnswer
    }

    override suspend fun signIn(
        server: Server,
        userName: String,
        password: Secret,
    ): Outcome<Account> {
        signIns += Triple(server, userName, password)
        return waitFor(signInAnswer)
    }

    override suspend fun isQuickConnectEnabled(server: Server): Outcome<Boolean> =
        quickConnectEnabled

    override fun quickConnect(server: Server): Flow<QuickConnectState> =
        quickConnectFlows.removeFirst()

    override suspend fun lastAccount(): Account? = last

    override suspend fun open(account: Account): Outcome<Unit> {
        opened += account
        if (openAnswer is Outcome.Success) currentAccount.value = account
        return openAnswer
    }

    var serverVersionAnswer: Outcome<String> = Outcome.Success("10.11.5")

    override suspend fun serverVersion() = serverVersionAnswer

    var signOutAnswer: Outcome<Unit> = Outcome.Success(Unit)
    var signOuts = 0

    override suspend fun signOut(): Outcome<Unit> {
        signOuts++
        return signOutAnswer
    }

    var languagesAnswer: Outcome<LanguageSettings> = Outcome.Success(LanguageSettings())
    var setLanguagesAnswer: Outcome<Unit> = Outcome.Success(Unit)
    val languageChanges = mutableListOf<LanguageSettings>()

    /** When set, [languages] waits for it. */
    var languagesCall: CompletableDeferred<Outcome<LanguageSettings>>? = null

    override suspend fun languages() = languagesCall?.await() ?: languagesAnswer

    override suspend fun setLanguages(languages: LanguageSettings): Outcome<Unit> {
        languageChanges += languages
        return setLanguagesAnswer
    }

    /** The saved override of each show or film. */
    val trackOverrides = mutableMapOf<String, TrackOverride>()

    override suspend fun trackOverride(id: String) = trackOverrides[id] ?: TrackOverride()

    override suspend fun changeTrackOverride(
        id: String,
        change: (TrackOverride) -> TrackOverride,
    ): Outcome<Unit> {
        val changed = change(trackOverride(id))
        if (changed == TrackOverride()) trackOverrides.remove(id) else trackOverrides[id] = changed
        return Outcome.Success(Unit)
    }

    private suspend fun <T> waitFor(answer: CompletableDeferred<T>): T =
        try {
            answer.await()
        } catch (e: CancellationException) {
            cancelled++
            throw e
        }
}

val SERVER = Server("id", "Home", "http://192.168.1.20:8096")
val ACCOUNT = Account(SERVER, User("u", "Alex"))
