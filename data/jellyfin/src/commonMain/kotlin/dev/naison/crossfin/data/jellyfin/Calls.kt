package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.exception.InvalidContentException
import org.jellyfin.sdk.api.client.exception.InvalidStatusException

internal fun ApiClientException.toDataError(): DataError = when (this) {
    is InvalidStatusException -> when (status) {
        401 -> DataError.Unauthorized
        403 -> DataError.Forbidden
        404 -> DataError.NotFound
        else -> DataError.Unexpected
    }
    is InvalidContentException -> DataError.Unexpected
    // TimeoutException, SecureConnectionException and other I/O failures.
    else -> DataError.Unreachable
}

internal suspend fun <T> call(block: suspend () -> T): Outcome<T> = try {
    Outcome.Success(block())
} catch (e: ApiClientException) {
    Outcome.Failure(e.toDataError())
}
