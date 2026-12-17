package dev.naison.crossfin.ui.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.User
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** A tile of "Who's watching?". [saved]: the account is saved on this TV and opens without a password. */
data class UserTile(val user: User, val saved: Account? = null)

sealed interface UsersUiState {
    data object Loading : UsersUiState

    /** [users] is empty when the server shows no account and none is saved on this TV: board SignUsersNone. */
    data class Loaded(val users: List<UserTile>) : UsersUiState

    /** Board ShErr1. */
    data object Unreachable : UsersUiState
}

/**
 * Boards SignUsers, SignUsersNone: the accounts the server shows and those saved on this TV for this
 * server, one tile per user. A saved account opens at once ("Always ask for the password" is Off by
 * default); [onExpired] opens its password form when the server ended its sign in (board SignExpired).
 */
class UsersViewModel(
    private val accounts: AccountRepository,
    private val server: Server,
    private val onSignedIn: () -> Unit,
    private val onExpired: (User) -> Unit,
) : ViewModel() {
    private val _state = MutableStateFlow<UsersUiState>(UsersUiState.Loading)
    val state: StateFlow<UsersUiState> = _state.asStateFlow()
    private var opening: Job? = null

    init {
        load()
    }

    fun load() {
        _state.value = UsersUiState.Loading
        viewModelScope.launch {
            val saved = accounts.savedAccounts.first().filter { it.server.id == server.id }
            _state.value = when (val public = accounts.publicUsers(server)) {
                is Outcome.Success -> {
                    val tiles = public.value.map { user -> UserTile(user, saved.firstOrNull { it.user.id == user.id }) }
                    val savedOnly = saved.filter { account -> public.value.none { it.id == account.user.id } }
                    UsersUiState.Loaded(tiles + savedOnly.map { UserTile(it.user, it) })
                }
                is Outcome.Failure -> UsersUiState.Unreachable
            }
        }
    }

    /** A saved account: opens it with its saved sign in. */
    fun open(account: Account) {
        if (opening?.isActive == true) return
        opening = viewModelScope.launch {
            when (val opened = accounts.open(account)) {
                is Outcome.Success -> onSignedIn()
                is Outcome.Failure ->
                    if (opened.error == DataError.Unauthorized) onExpired(account.user) else _state.value = UsersUiState.Unreachable
            }
        }
    }
}
