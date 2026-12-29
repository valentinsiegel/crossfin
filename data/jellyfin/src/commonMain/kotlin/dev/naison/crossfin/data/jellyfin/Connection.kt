package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.log
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The signed in account and its API client, shared by the repositories. */
@SingleIn(AppScope::class)
@Inject
internal class Connection(
    private val http: Http,
    val store: AccountStore,
    private val coroutines: AppCoroutines,
) {
    class Signed(val account: StoredAccount, val api: Api) {
        /** The id saved with the account, which has dashes; read in either form. */
        val userId: String = account.userId.toId()

        /** [Api.authorization]. */
        val authorization = api.authorization
    }

    private val signed = MutableStateFlow<Signed?>(null)
    val current: StateFlow<Signed?> = signed

    private val signedAccount = MutableStateFlow<Account?>(null)
    val account: StateFlow<Account?> = signedAccount

    suspend fun api(address: String, token: Secret? = null): Api =
        http.api(address, store.deviceId(), token)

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
     * Runs [block] off the main thread (an answer is decoded in the calling coroutine) and turns
     * every failure but cancellation into an [Outcome.Failure].
     */
    suspend fun <T> call(block: suspend () -> T): Outcome<T> =
        withContext(coroutines.io) {
            try {
                Outcome.Success(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: RequestFailure) {
                log("request failed", e)
                Outcome.Failure(e.toDataError())
            } catch (e: Exception) {
                log("request failed", e)
                Outcome.Failure(DataError.Unexpected)
            }
        }
}
