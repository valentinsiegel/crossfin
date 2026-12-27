package dev.naison.crossfin.ui.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.core.User
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * A tile of "Who's watching?". [saved]: the account is saved on this TV and opens without a
 * password. [current]: the user signed in now.
 */
data class UserTile(val user: User, val saved: Account? = null, val current: Boolean = false)

sealed interface UsersUiState {
    data object Loading : UsersUiState

    /**
     * [users] is empty when the server shows no account and none is saved on this TV: board
     * SignUsersNone.
     */
    data class Loaded(val users: List<UserTile>) : UsersUiState

    /** Board ShErr1. */
    data object Unreachable : UsersUiState
}

/**
 * Boards SignUsers, SignUsersNone, SwB1, SwTbL2: the user signed in, if any, then the accounts
 * saved on this TV for this server, shown at once, then after them the accounts the server shows,
 * one tile per user. Without the server's list, the saved accounts stay; with none saved, the
 * full-screen error. A saved account opens at once, or with "Always ask for the password" on,
 * [onPassword] opens its password form; [onExpired] opens it when the server ended its sign in
 * (board SignExpired).
 */
@AssistedInject
class UsersViewModel(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    @Assisted private val server: Server,
    @Assisted private val onSignedIn: (Account) -> Unit,
    @Assisted private val onPassword: (User) -> Unit,
    @Assisted private val onExpired: (User) -> Unit,
) : ViewModel() {
    @AssistedFactory
    fun interface Factory {
        fun create(
            server: Server,
            onSignedIn: (Account) -> Unit,
            onPassword: (User) -> Unit,
            onExpired: (User) -> Unit,
        ): UsersViewModel
    }

    private val _state = MutableStateFlow<UsersUiState>(UsersUiState.Loading)
    val state: StateFlow<UsersUiState> = _state.asStateFlow()
    private var opening: Job? = null

    init {
        load()
    }

    fun load() {
        _state.value = UsersUiState.Loading
        viewModelScope.launch {
            val current = accounts.currentAccount.value
            val saved =
                accounts.savedAccounts
                    .first()
                    .filter { it.server.id == server.id }
                    .map {
                        val signedIn =
                            it.server.id == current?.server?.id && it.user.id == current.user.id
                        UserTile(it.user, it, signedIn)
                    }
                    .sortedByDescending { it.current }
            if (saved.isNotEmpty()) _state.value = UsersUiState.Loaded(saved)
            when (val public = accounts.publicUsers(server)) {
                is Outcome.Success -> {
                    val others =
                        public.value.filter { user -> saved.none { it.user.id == user.id } }
                    _state.value = UsersUiState.Loaded(saved + others.map { UserTile(it) })
                }
                is Outcome.Failure -> if (saved.isEmpty()) _state.value = UsersUiState.Unreachable
            }
        }
    }

    /**
     * A saved account: opens it with its saved sign in, or its password form ("Always ask for the
     * password").
     */
    fun open(account: Account) {
        if (opening?.isActive == true) return
        opening = viewModelScope.launch {
            if (settings.signIn.first().alwaysAskPassword) return@launch onPassword(account.user)
            when (val opened = accounts.open(account)) {
                is Outcome.Success -> onSignedIn(account)
                is Outcome.Failure ->
                    if (opened.error == DataError.Unauthorized) onExpired(account.user)
                    else _state.value = UsersUiState.Unreachable
            }
        }
    }
}
