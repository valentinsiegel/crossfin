package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.exception.InvalidContentException
import org.jellyfin.sdk.api.client.exception.InvalidStatusException

internal fun ApiClientException.toDataError(): DataError =
    when (this) {
        is InvalidStatusException ->
            when (status) {
                401 -> DataError.Unauthorized
                403 -> DataError.Forbidden
                404 -> DataError.NotFound
                // What a reverse proxy answers when the server behind it is stopped.
                502,
                503,
                504 -> DataError.Unreachable
                else -> DataError.Unexpected
            }
        is InvalidContentException -> DataError.Unexpected
        // TimeoutException, SecureConnectionException and other I/O failures.
        else -> DataError.Unreachable
    }

/** An answer the app cannot use, such as a missing field. Maps to [DataError.Unexpected]. */
internal fun unusable(what: String): Nothing = throw InvalidContentException(what)

/**
 * Runs [block] off the main thread (the SDK reads and decodes the response in the calling
 * coroutine) and turns every failure but cancellation into an [Outcome.Failure].
 */
internal suspend fun <T> call(block: suspend () -> T): Outcome<T> =
    withContext(Dispatchers.IO) {
        try {
            Outcome.Success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiClientException) {
            Outcome.Failure(e.toDataError())
        } catch (e: Exception) {
            Outcome.Failure(DataError.Unexpected)
        }
    }

/**
 * A request's result; [DataError.Unauthorized] (the sign in ended) and cancellation are thrown, not
 * caught.
 */
internal suspend fun <T> runCatchingRequest(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: ApiClientException) {
        if (e.toDataError() == DataError.Unauthorized) throw e
        Result.failure(e)
    } catch (e: Exception) {
        Result.failure(e)
    }

/** A secondary request of a screen, which never fails the screen: a failure gives [fallback]. */
internal suspend fun <T> secondary(fallback: T, block: suspend () -> T): T =
    runCatchingRequest(block).getOrDefault(fallback)
