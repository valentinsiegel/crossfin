package dev.naison.crossfin.core

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

data class Server(val id: String, val name: String, val address: String)

data class User(val id: String, val name: String)

/** A user signed in on a server, saved on this device. */
data class Account(val server: Server, val user: User)

sealed interface ConnectResult {
    data class Found(val server: Server) : ConnectResult

    /**
     * Board SignAddrErr: no Jellyfin server answered at any of these addresses, in the order tried.
     */
    data class NotFound(val triedAddresses: List<String>) : ConnectResult
}

/** Boards SignQuick, SignQuickOk, SignQuickExpired, SignQuickErr. */
sealed interface QuickConnectState {
    data class Waiting(val code: String) : QuickConnectState

    /** The code was accepted on the other device; signing in. */
    data class Accepted(val code: String) : QuickConnectState

    data class SignedIn(val account: Account) : QuickConnectState

    /**
     * The server forgot the code (it keeps one 10 minutes). Collect the flow again for a new code.
     */
    data class Expired(val code: String) : QuickConnectState

    /** [code] is null when no code could be obtained. Collect the flow again to retry. */
    data class Failed(val code: String?, val error: DataError) : QuickConnectState
}

/**
 * The signed-in user's language settings, kept on the server (Settings › Subtitles and Audio,
 * boards SetSubs, SetAudio): ISO 639-2 codes as Jellyfin keeps them. [audio] null: the video's
 * default track ("Original language"); [subtitles] null: "None".
 */
data class LanguageSettings(val audio: String? = null, val subtitles: String? = null)

/**
 * The tracks a user chose in the player for a show or a film, where they are not the ones
 * [LanguageSettings] give. Null [audio] or [subtitles]: no choice, the settings apply.
 */
@Serializable
data class TrackOverride(val audio: AudioChoice? = null, val subtitles: SubtitleChoice? = null)

/** A chosen audio track: its language as the server stores it, and its [AudioTrack.index]. */
@Serializable data class AudioChoice(val language: String?, val index: Int)

/** Chosen subtitles: the track's language, kind and [SubtitleTrack.index]; null [index]: off. */
@Serializable
data class SubtitleChoice(
    val language: String? = null,
    val forced: Boolean = false,
    val external: Boolean = false,
    val index: Int? = null,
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

    /**
     * Saves the account and makes it current. [DataError.Unauthorized] = 401, [DataError.Forbidden]
     * = 403.
     */
    suspend fun signIn(server: Server, userName: String, password: Secret): Outcome<Account>

    suspend fun isQuickConnectEnabled(server: Server): Outcome<Boolean>

    /**
     * Asks for a code and waits for it. Ends after [QuickConnectState.SignedIn], Expired or Failed.
     */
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

    /** The current user's [TrackOverride] for a show or a film ([id]), kept on this device. */
    suspend fun trackOverride(id: String): TrackOverride

    /** Saves what [change] gives for the override of [id]; one without a choice is removed. */
    suspend fun changeTrackOverride(
        id: String,
        change: (TrackOverride) -> TrackOverride,
    ): Outcome<Unit>

    /** Ends the session on the server and removes the current account from this device. */
    suspend fun signOut(): Outcome<Unit>
}

/**
 * The account "Sign in automatically" opens (Settings › Account), [last] being the account used
 * last: null when Off, with "Always ask for the password" on, or for an account no longer saved.
 */
suspend fun autoSignInAccount(
    accounts: AccountRepository,
    settings: SettingsRepository,
    last: Account,
): Account? {
    val signIn = settings.signIn.first()
    return when (val auto = if (signIn.alwaysAskPassword) AutoSignIn.Off else signIn.autoSignIn) {
        AutoSignIn.LastUsed -> last
        AutoSignIn.Off -> null
        is AutoSignIn.Account ->
            accounts.savedAccounts.first().firstOrNull {
                it.server.id == auto.serverId && it.user.id == auto.userId
            }
    }
}
