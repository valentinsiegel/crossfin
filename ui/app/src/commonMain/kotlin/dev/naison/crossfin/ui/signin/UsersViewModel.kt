package dev.naison.crossfin.ui.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface UsersUiState {
    data object Loading : UsersUiState

    /** [users] can be empty: board SignUsersNone. */
    data class Loaded(val users: List<User>) : UsersUiState

    /** Board ShErr1. */
    data object Unreachable : UsersUiState
}

/** Boards SignUsers, SignUsersNone: the accounts the server shows. */
class UsersViewModel(private val accounts: AccountRepository, private val server: Server) : ViewModel() {
    private val _state = MutableStateFlow<UsersUiState>(UsersUiState.Loading)
    val state: StateFlow<UsersUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.value = UsersUiState.Loading
        viewModelScope.launch {
            _state.value = when (val users = accounts.publicUsers(server)) {
                is Outcome.Success -> UsersUiState.Loaded(users.value)
                is Outcome.Failure -> UsersUiState.Unreachable
            }
        }
    }
}
