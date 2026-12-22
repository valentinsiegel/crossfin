package dev.naison.crossfin.ui.start

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.AutoSignIn
import dev.naison.crossfin.core.SettingsRepository
import kotlinx.coroutines.flow.first
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.Screen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Opens the account of "Sign in automatically" at start (Settings › Account), then replaces the back stack with
 * Home or the right sign in screen through [replace]. Stays on the start screen, or shows the full-screen error
 * when the server cannot be reached. Off, "Always ask for the password" on, or an account no longer saved:
 * "Who's watching?" of the last account's server.
 */
class StartViewModel(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val replace: (List<Screen>) -> Unit,
) : ViewModel() {
    private val _unreachable = MutableStateFlow(false)

    /** True: board ShErr1 in place of the start screen. */
    val unreachable: StateFlow<Boolean> = _unreachable.asStateFlow()

    init {
        restore()
    }

    fun restore() {
        _unreachable.value = false
        viewModelScope.launch {
            val last = accounts.lastAccount() ?: return@launch replace(listOf(Screen.Servers))
            val signIn = settings.signIn.first()
            val auto = if (signIn.alwaysAskPassword) AutoSignIn.Off else signIn.autoSignIn
            val account = when (auto) {
                AutoSignIn.LastUsed -> last
                AutoSignIn.Off -> null
                is AutoSignIn.Account ->
                    accounts.savedAccounts.first().firstOrNull { it.server.id == auto.serverId && it.user.id == auto.userId }
            } ?: return@launch replace(listOf(Screen.Servers, Screen.Users(last.server)))
            when (val opened = accounts.open(account)) {
                is Outcome.Success -> replace(listOf(Screen.Home))
                is Outcome.Failure ->
                    if (opened.error == DataError.Unauthorized) {
                        val password = Screen.Password(account.server, account.user.name, expired = true)
                        replace(listOf(Screen.Servers, Screen.Users(account.server), password))
                    } else {
                        _unreachable.value = true
                    }
            }
        }
    }
}
