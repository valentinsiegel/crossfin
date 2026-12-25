package dev.naison.crossfin.core

/** Result of every call to the server. */
sealed interface Outcome<out T> {
    data class Success<out T>(val value: T) : Outcome<T>

    data class Failure(val error: DataError) : Outcome<Nothing>
}

enum class DataError {
    /** No answer: network down, server off, wrong address, timeout, TLS failure. */
    Unreachable,

    /**
     * HTTP 401. On sign in: wrong user name or password. Elsewhere: the server ended the saved sign
     * in.
     */
    Unauthorized,

    /**
     * HTTP 403. On sign in: the account is disabled, locked or not allowed from here or at this
     * time.
     */
    Forbidden,

    /** HTTP 404. */
    NotFound,

    /** Any other answer the app cannot use. */
    Unexpected,
}

inline fun <T, R> Outcome<T>.map(transform: (T) -> R): Outcome<R> =
    when (this) {
        is Outcome.Success -> Outcome.Success(transform(value))
        is Outcome.Failure -> this
    }

/** Writes a failure to the log: for a result that nothing shows. [what] names the call. */
fun Outcome<*>.logFailure(what: String) {
    if (this is Outcome.Failure) log("$what failed: $error")
}
