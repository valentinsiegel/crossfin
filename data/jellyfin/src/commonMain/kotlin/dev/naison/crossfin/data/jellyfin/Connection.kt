package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.model.DeviceInfo
import org.jellyfin.sdk.model.UUID
import org.jellyfin.sdk.model.serializer.toUUID

/** The signed in account and its API client, shared by the repositories. */
@SingleIn(AppScope::class)
@Inject
internal class Connection(
    private val jellyfin: Jellyfin,
    val store: AccountStore,
    @Named("deviceName") private val deviceName: String,
) {
    class Signed(val account: StoredAccount, val api: ApiClient) {
        val userId: UUID = account.userId.toUUID()
    }

    private val signed = MutableStateFlow<Signed?>(null)
    val current: StateFlow<Signed?> = signed

    private val signedAccount = MutableStateFlow<Account?>(null)
    val account: StateFlow<Account?> = signedAccount

    suspend fun api(address: String, token: String? = null): ApiClient =
        jellyfin.createApi(
            baseUrl = address,
            accessToken = token,
            deviceInfo = DeviceInfo(id = store.deviceId(), name = deviceName),
        )

    // One change at a time: [current] and [account] are two values for one account.
    private val changes = Mutex()

    suspend fun signIn(account: StoredAccount) = changes.withLock {
        signed.value = Signed(account, api(account.address, account.token))
        signedAccount.value = account.toAccount()
    }

    suspend fun signOut() = changes.withLock {
        signed.value = null
        signedAccount.value = null
    }

    /** Runs [block] with the signed in account. No account gives [DataError.Unauthorized]. */
    suspend fun <T> withUser(block: suspend Signed.() -> T): Outcome<T> {
        val current = signed.value ?: return Outcome.Failure(DataError.Unauthorized)
        return call { current.block() }
    }
}
