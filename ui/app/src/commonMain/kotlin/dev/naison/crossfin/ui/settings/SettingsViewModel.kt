package dev.naison.crossfin.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.Screen
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [askSignOut]: the "Sign out?" window (board SetSignOutAsk). [signOutFailed]: the toast "Can't sign out". */
data class SettingsUiState(
    val userName: String,
    val serverName: String,
    val askSignOut: Boolean = false,
    val signOutFailed: Boolean = false,
)

/** What the user can do in Settings. Default bodies do nothing, for screenshots. */
interface SettingsActions {
    fun switchUser() {}
    fun signOut() {}
    fun confirmSignOut() {}
    fun cancelSignOut() {}
    fun toastShown() {}
    fun back() {}
}

/**
 * Settings › Account (boards SetAccount, SetSignOutAsk, HandNew2). "Switch user" and "Sign out" open
 * "Who's watching?" on the same server, through [replace]; after "Switch user" the account stays
 * saved on this TV.
 */
class SettingsViewModel(
    private val accounts: AccountRepository,
    private val replace: (List<Screen>) -> Unit,
    private val leave: () -> Unit,
) : ViewModel(), SettingsActions {
    private val account = accounts.currentAccount.value
    private val _state = MutableStateFlow(SettingsUiState(account?.user?.name.orEmpty(), account?.server?.name.orEmpty()))
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()
    private var signingOut: Job? = null

    override fun switchUser() = whoIsWatching()

    override fun signOut() = _state.update { it.copy(askSignOut = true) }

    override fun cancelSignOut() = _state.update { it.copy(askSignOut = false) }

    override fun confirmSignOut() {
        if (signingOut?.isActive == true) return
        signingOut = viewModelScope.launch {
            when (accounts.signOut()) {
                is Outcome.Success -> whoIsWatching()
                is Outcome.Failure -> _state.update { it.copy(askSignOut = false, signOutFailed = true) }
            }
        }
    }

    override fun toastShown() = _state.update { it.copy(signOutFailed = false) }

    override fun back() = leave()

    /** "Who's watching?" of the account's server; Back from there goes to the server choice. */
    private fun whoIsWatching() {
        val server = account?.server ?: return replace(listOf(Screen.Servers))
        replace(listOf(Screen.Servers, Screen.Users(server)))
    }
}
