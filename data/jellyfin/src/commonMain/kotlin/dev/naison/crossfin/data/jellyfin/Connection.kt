package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.log
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.util.AuthorizationHeaderBuilder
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
    private val coroutines: AppCoroutines,
) {
    class Signed(val account: StoredAccount, val api: ApiClient) {
        val userId: UUID = account.userId.toUUID()

        /**
         * The Authorization header [api] sends, for the requests the player and the image loader
         * make themselves: no URL holds the token.
         */
        val authorization =
            Secret(
                AuthorizationHeaderBuilder.buildHeader(
                    clientName = api.clientInfo.name,
                    clientVersion = api.clientInfo.version,
                    deviceId = api.deviceInfo.id,
                    deviceName = api.deviceInfo.name,
                    accessToken = api.accessToken,
                ),
            )
    }

    private val signed = MutableStateFlow<Signed?>(null)
    val current: StateFlow<Signed?> = signed

    private val signedAccount = MutableStateFlow<Account?>(null)
    val account: StateFlow<Account?> = signedAccount

    suspend fun api(address: String, token: Secret? = null): ApiClient =
        jellyfin.createApi(
            baseUrl = address,
            accessToken = token?.reveal(),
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

    /**
     * Runs [block] off the main thread (the SDK reads and decodes the response in the calling
     * coroutine) and turns every failure but cancellation into an [Outcome.Failure].
     */
    suspend fun <T> call(block: suspend () -> T): Outcome<T> =
        withContext(coroutines.io) {
            try {
                Outcome.Success(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiClientException) {
                log("request failed", e)
                Outcome.Failure(e.toDataError())
            } catch (e: Exception) {
                log("request failed", e)
                Outcome.Failure(DataError.Unexpected)
            }
        }
}
