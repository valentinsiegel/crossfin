package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.log
import kotlinx.coroutines.CancellationException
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
        log("request failed", e)
        Result.failure(e)
    } catch (e: Exception) {
        log("request failed", e)
        Result.failure(e)
    }

/** A secondary request of a screen, which never fails the screen: a failure gives [fallback]. */
internal suspend fun <T> secondary(fallback: T, block: suspend () -> T): T =
    runCatchingRequest(block).getOrDefault(fallback)
