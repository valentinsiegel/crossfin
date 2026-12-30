package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.log
import kotlinx.coroutines.CancellationException

/**
 * Why a request gave no result. The messages hold no address and no part of an answer: they are
 * logged.
 */
internal sealed class RequestFailure(message: String) : Exception(message) {
    /** An answer with a status that is not 2xx. */
    class Status(val status: Int) : RequestFailure("HTTP $status")

    /** An answer the app cannot use, or a request that could not be written. */
    class Unusable(what: String) : RequestFailure(what)

    /** No answer: a timeout, a refused or lost connection, a failed TLS handshake. */
    class Unreachable(what: String) : RequestFailure(what)
}

internal fun RequestFailure.toDataError(): DataError =
    when (this) {
        is RequestFailure.Status ->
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
        is RequestFailure.Unusable -> DataError.Unexpected
        is RequestFailure.Unreachable -> DataError.Unreachable
    }

/** An answer the app cannot use, such as a missing field. Maps to [DataError.Unexpected]. */
internal fun unusable(what: String): Nothing = throw RequestFailure.Unusable(what)

/**
 * A request's result; [DataError.Unauthorized] (the sign in ended) and cancellation are thrown, not
 * caught.
 */
internal suspend fun <T> runCatchingRequest(block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: RequestFailure) {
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
