package dev.naison.crossfin.ui

import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError

/**
 * When the server ended the saved sign in ([error] is Unauthorized), opens the password form of
 * that account (board SignExpired) and returns true. Else returns false and does nothing.
 */
fun signInAgainIfEnded(
    error: DataError,
    accounts: AccountRepository,
    replace: (List<Screen>) -> Unit,
): Boolean {
    val account = accounts.currentAccount.value
    if (error != DataError.Unauthorized || account == null) return false
    replace(
        listOf(
            Screen.Servers,
            Screen.Users(account.server),
            Screen.Password(account.server, account.user.name, expired = true),
        ),
    )
    return true
}
