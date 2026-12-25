package dev.naison.crossfin.data.jellyfin

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.TrackOverride
import dev.naison.crossfin.core.User
import dev.naison.crossfin.core.log
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

@Serializable
internal data class StoredAccount(
    val serverId: String,
    val serverName: String,
    val address: String,
    val userId: String,
    val userName: String,
    val token: Secret,
) {
    fun toAccount(): Account =
        Account(Server(serverId, serverName, address), User(userId, userName))

    fun isSameAs(account: Account): Boolean =
        serverId == account.server.id && userId == account.user.id
}

/** Device id, accounts and each account's track overrides, saved on this device. */
@SingleIn(AppScope::class)
@Inject
internal class AccountStore(private val store: DataStore<Preferences>) {
    private val deviceIdKey = stringPreferencesKey("device_id")
    private val accountsKey = stringPreferencesKey("accounts")
    private val lastKey = stringPreferencesKey("last_account")

    val accounts: Flow<List<StoredAccount>> = store.data.map { it.accounts() }

    @OptIn(ExperimentalUuidApi::class)
    suspend fun deviceId(): String {
        store.data.first()[deviceIdKey]?.let {
            return it
        }
        var id = ""
        store.edit { prefs ->
            id = prefs[deviceIdKey] ?: Uuid.random().toString().also { prefs[deviceIdKey] = it }
        }
        return id
    }

    suspend fun last(): StoredAccount? {
        val prefs = store.data.first()
        val last = prefs[lastKey] ?: return null
        return prefs.accounts().firstOrNull { it.key() == last }
    }

    /**
     * Saves [account], replacing the same user on the same server, and makes it the last one used.
     */
    suspend fun save(account: StoredAccount) {
        store.edit { prefs ->
            prefs[accountsKey] =
                STORED.encodeToString(
                    prefs.accounts().filterNot { it.key() == account.key() } + account,
                )
            prefs[lastKey] = account.key()
        }
    }

    suspend fun setLast(account: StoredAccount) {
        store.edit { it[lastKey] = account.key() }
    }

    suspend fun remove(account: StoredAccount) {
        store.edit { prefs ->
            prefs[accountsKey] =
                STORED.encodeToString(prefs.accounts().filterNot { it.key() == account.key() })
            if (prefs[lastKey] == account.key()) prefs.remove(lastKey)
            prefs
                .asMap()
                .keys
                .filter { it.name.startsWith(trackPrefix(account)) }
                .forEach { prefs.remove(it) }
        }
    }

    /**
     * The [TrackOverride] of [account] for a show or a film ([id]); one that cannot be read counts
     * as none.
     */
    suspend fun trackOverride(account: StoredAccount, id: String): TrackOverride =
        store.data
            .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
            .first()[trackKey(account, id)]
            .toOverride()

    /** An override without a choice is not kept. */
    suspend fun changeTrackOverride(
        account: StoredAccount,
        id: String,
        change: (TrackOverride) -> TrackOverride,
    ) {
        val key = trackKey(account, id)
        store.edit { prefs ->
            val changed = change(prefs[key].toOverride())
            if (changed == TrackOverride()) prefs.remove(key)
            else prefs[key] = STORED.encodeToString(changed)
        }
    }

    private fun trackPrefix(account: StoredAccount) = "tracks/${account.key()}/"

    private fun trackKey(account: StoredAccount, id: String) =
        stringPreferencesKey(trackPrefix(account) + id)

    private fun String?.toOverride(): TrackOverride =
        try {
            this?.let { STORED.decodeFromString<TrackOverride>(it) } ?: TrackOverride()
        } catch (e: SerializationException) {
            TrackOverride()
        }

    // Unreadable saved accounts count as none: the user signs in again.
    private fun Preferences.accounts(): List<StoredAccount> =
        try {
            this[accountsKey]?.let { STORED.decodeFromString<List<StoredAccount>>(it) }.orEmpty()
        } catch (e: SerializationException) {
            // Without the exception: its message quotes the text, which holds the tokens.
            log("saved accounts not readable")
            emptyList()
        }

    private fun StoredAccount.key() = "$serverId/$userId"
}
