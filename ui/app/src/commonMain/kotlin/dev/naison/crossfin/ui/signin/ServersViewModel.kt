package dev.naison.crossfin.ui.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.Server
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [searched]: the last search has ended. */
data class ServersUiState(val servers: List<Server> = emptyList(), val searched: Boolean = false)

/** Boards SignServer, SignServerNone: servers found on the local network. */
@Inject
class ServersViewModel(private val accounts: AccountRepository) : ViewModel() {
    private val _state = MutableStateFlow(ServersUiState())
    val state: StateFlow<ServersUiState> = _state.asStateFlow()
    private var search: Job? = null

    init {
        search()
    }

    fun search() {
        search?.cancel()
        _state.update { it.copy(searched = false) }
        search = viewModelScope.launch {
            accounts.findServers().collect { server ->
                _state.update { s ->
                    if (s.servers.any { it.id == server.id }) s
                    else s.copy(servers = s.servers + server)
                }
            }
            _state.update { it.copy(searched = true) }
        }
    }
}
