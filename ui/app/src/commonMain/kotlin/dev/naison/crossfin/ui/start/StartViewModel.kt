package dev.naison.crossfin.ui.start

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.Screen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Restores the last account at start, then replaces the back stack with Home or the right sign in
 * screen through [navigate]. Stays on the start screen, or shows the full-screen error when the
 * server cannot be reached.
 */
class StartViewModel(
    private val accounts: AccountRepository,
    private val navigate: (List<Screen>) -> Unit,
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
            val account = accounts.lastAccount() ?: return@launch navigate(listOf(Screen.Servers))
            when (val opened = accounts.open(account)) {
                is Outcome.Success -> navigate(listOf(Screen.Home))
                is Outcome.Failure ->
                    if (opened.error == DataError.Unauthorized) {
                        val password = Screen.Password(account.server, account.user.name, expired = true)
                        navigate(listOf(Screen.Servers, Screen.Users(account.server), password))
                    } else {
                        _unreachable.value = true
                    }
            }
        }
    }
}
