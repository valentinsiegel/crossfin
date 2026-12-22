package dev.naison.crossfin.data.jellyfin

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.User
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@Serializable
internal data class StoredAccount(
    val serverId: String,
    val serverName: String,
    val address: String,
    val userId: String,
    val userName: String,
    val token: String,
) {
    fun toAccount() = Account(Server(serverId, serverName, address), User(userId, userName))

    fun isSameAs(account: Account) = serverId == account.server.id && userId == account.user.id
}

/** Device id and accounts saved on this device. */
@SingleIn(AppScope::class)
@Inject
internal class AccountStore(private val store: DataStore<Preferences>) {
    private val deviceIdKey = stringPreferencesKey("device_id")
    private val accountsKey = stringPreferencesKey("accounts")
    private val lastKey = stringPreferencesKey("last_account")

    val accounts: Flow<List<StoredAccount>> = store.data.map { it.accounts() }

    @OptIn(ExperimentalUuidApi::class)
    suspend fun deviceId(): String {
        store.data.first()[deviceIdKey]?.let { return it }
        var id = ""
        store.edit { prefs -> id = prefs[deviceIdKey] ?: Uuid.random().toString().also { prefs[deviceIdKey] = it } }
        return id
    }

    suspend fun last(): StoredAccount? {
        val prefs = store.data.first()
        val last = prefs[lastKey] ?: return null
        return prefs.accounts().firstOrNull { it.key() == last }
    }

    /** Saves [account], replacing the same user on the same server, and makes it the last one used. */
    suspend fun save(account: StoredAccount) {
        store.edit { prefs ->
            prefs[accountsKey] = Json.encodeToString(prefs.accounts().filterNot { it.key() == account.key() } + account)
            prefs[lastKey] = account.key()
        }
    }

    suspend fun setLast(account: StoredAccount) {
        store.edit { it[lastKey] = account.key() }
    }

    suspend fun remove(account: StoredAccount) {
        store.edit { prefs ->
            prefs[accountsKey] = Json.encodeToString(prefs.accounts().filterNot { it.key() == account.key() })
            if (prefs[lastKey] == account.key()) prefs.remove(lastKey)
        }
    }

    // Unreadable saved accounts count as none: the user signs in again.
    private fun Preferences.accounts(): List<StoredAccount> = try {
        this[accountsKey]?.let { Json.decodeFromString<List<StoredAccount>>(it) }.orEmpty()
    } catch (e: SerializationException) {
        emptyList()
    }

    private fun StoredAccount.key() = "$serverId/$userId"
}
