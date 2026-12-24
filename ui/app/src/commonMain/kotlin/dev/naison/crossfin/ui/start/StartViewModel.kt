package dev.naison.crossfin.ui.start

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.AutoSignIn
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.ui.Screen
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The account "Sign in automatically" opens (Settings › Account), [last] being the account used
 * last: null when Off, with "Always ask for the password" on, or for an account no longer saved.
 */
internal suspend fun autoSignInAccount(
    accounts: AccountRepository,
    settings: SettingsRepository,
    last: Account,
): Account? {
    val signIn = settings.signIn.first()
    return when (val auto = if (signIn.alwaysAskPassword) AutoSignIn.Off else signIn.autoSignIn) {
        AutoSignIn.LastUsed -> last
        AutoSignIn.Off -> null
        is AutoSignIn.Account ->
            accounts.savedAccounts.first().firstOrNull {
                it.server.id == auto.serverId && it.user.id == auto.userId
            }
    }
}

/**
 * Opens the account of "Sign in automatically" at start (Settings › Account), then replaces the
 * back stack with Home or the right sign in screen through [replace]. Stays on the start screen, or
 * shows the full-screen error when the server cannot be reached. Off, "Always ask for the password"
 * on, or an account no longer saved: "Who's watching?" of the last account's server. The next
 * screen comes once [settingsRead] returns.
 */
@AssistedInject
class StartViewModel(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    @Assisted private val replace: (List<Screen>) -> Unit,
    @Assisted private val settingsRead: suspend () -> Unit = {},
) : ViewModel() {
    @AssistedFactory
    fun interface Factory {
        fun create(
            replace: (List<Screen>) -> Unit,
            settingsRead: suspend () -> Unit,
        ): StartViewModel
    }

    private val _unreachable = MutableStateFlow(false)

    /** True: board ShErr1 in place of the start screen. */
    val unreachable: StateFlow<Boolean> = _unreachable.asStateFlow()

    init {
        restore()
    }

    fun restore() {
        _unreachable.value = false
        viewModelScope.launch {
            // Read with the account opening: the next screen shows the stored settings from its
            // first frame.
            val read = async { settingsRead() }
            suspend fun moveOn(screens: List<Screen>) {
                read.await()
                replace(screens)
            }
            val last = accounts.lastAccount() ?: return@launch moveOn(listOf(Screen.Servers))
            val account =
                autoSignInAccount(accounts, settings, last)
                    ?: return@launch moveOn(listOf(Screen.Servers, Screen.Users(last.server)))
            when (val opened = accounts.open(account)) {
                is Outcome.Success -> moveOn(listOf(Screen.Home))
                is Outcome.Failure ->
                    if (opened.error == DataError.Unauthorized) {
                        val password =
                            Screen.Password(account.server, account.user.name, expired = true)
                        moveOn(listOf(Screen.Servers, Screen.Users(account.server), password))
                    } else {
                        _unreachable.value = true
                    }
            }
        }
    }
}
