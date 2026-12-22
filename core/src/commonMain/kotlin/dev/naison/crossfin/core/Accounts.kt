package dev.naison.crossfin.core

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class Server(val id: String, val name: String, val address: String)

data class User(val id: String, val name: String)

/** A user signed in on a server, saved on this device. */
data class Account(val server: Server, val user: User)

sealed interface ConnectResult {
    data class Found(val server: Server) : ConnectResult

    /** Board SignAddrErr: no Jellyfin server answered at any of these addresses, in the order tried. */
    data class NotFound(val triedAddresses: List<String>) : ConnectResult
}

/** Boards SignQuick, SignQuickOk, SignQuickExpired, SignQuickErr. */
sealed interface QuickConnectState {
    data class Waiting(val code: String) : QuickConnectState

    /** The code was accepted on the other device; signing in. */
    data class Accepted(val code: String) : QuickConnectState

    data class SignedIn(val account: Account) : QuickConnectState

    /** The server forgot the code (it keeps one 10 minutes). Collect the flow again for a new code. */
    data class Expired(val code: String) : QuickConnectState

    /** [code] is null when no code could be obtained. Collect the flow again to retry. */
    data class Failed(val code: String?, val error: DataError) : QuickConnectState
}

/**
 * The signed-in user's language settings, kept on the server (Settings › Subtitles and Audio, boards SetSubs,
 * SetAudio): ISO 639-2 codes as Jellyfin keeps them. [audio] null: the video's default track ("Original
 * language"); [subtitles] null: "None". [keepAudio], [keepSubtitles]: "Keep my choice for the next episode".
 */
data class LanguageSettings(
    val audio: String? = null,
    val subtitles: String? = null,
    val keepAudio: Boolean = true,
    val keepSubtitles: Boolean = true,
)

interface AccountRepository {
    /** The account every other repository uses, or null when nobody is signed in. */
    val currentAccount: StateFlow<Account?>

    /** Accounts saved on this device. */
    val savedAccounts: Flow<List<Account>>

    /** Servers answering on the local network (UDP broadcast). Completes after a few seconds. */
    fun findServers(): Flow<Server>

    /** Tries the addresses derived from [address]. Check [isValidServerAddress] first. */
    suspend fun connect(address: String): ConnectResult

    /** Can be empty: hidden users, or server reached from outside its network. */
    suspend fun publicUsers(server: Server): Outcome<List<User>>

    /** Saves the account and makes it current. [DataError.Unauthorized] = 401, [DataError.Forbidden] = 403. */
    suspend fun signIn(server: Server, userName: String, password: String): Outcome<Account>

    suspend fun isQuickConnectEnabled(server: Server): Outcome<Boolean>

    /** Asks for a code and waits for it. Ends after [QuickConnectState.SignedIn], Expired or Failed. */
    fun quickConnect(server: Server): Flow<QuickConnectState>

    /** The account used last on this device, to restore at start. */
    suspend fun lastAccount(): Account?

    /**
     * Makes a saved account current after checking its sign in with the server.
     * [DataError.Unauthorized]: the server ended the saved sign in (board SignExpired).
     */
    suspend fun open(account: Account): Outcome<Unit>

    /** The Jellyfin version of the current account's server. */
    suspend fun serverVersion(): Outcome<String>

    /** The current user's [LanguageSettings], read from the server. */
    suspend fun languages(): Outcome<LanguageSettings>

    /** Saves [languages] on the server; the user's other settings there stay as they are. */
    suspend fun setLanguages(languages: LanguageSettings): Outcome<Unit>

    /** Ends the session on the server and removes the current account from this device. */
    suspend fun signOut(): Outcome<Unit>
}
