package dev.naison.crossfin.ui.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.QuickConnectState
import dev.naison.crossfin.core.Server
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Boards SignQuick, SignQuickOk, SignQuickExpired, SignQuickErr. The state is null until the server
 * gives a code. The server is asked only while the screen shows ([resume], [pause]); leaving the
 * screen stops it too.
 */
@AssistedInject
class QuickConnectViewModel(
    private val accounts: AccountRepository,
    @Assisted private val server: Server,
    @Assisted private val onSignedIn: (Account) -> Unit,
) : ViewModel() {
    @AssistedFactory
    fun interface Factory {
        fun create(server: Server, onSignedIn: (Account) -> Unit): QuickConnectViewModel
    }

    private val _state = MutableStateFlow<QuickConnectState?>(null)
    val state: StateFlow<QuickConnectState?> = _state.asStateFlow()
    private var session: Job? = null

    /** Asks for a code: "Get a new code", "Try again". */
    fun start() {
        session?.cancel()
        _state.value = null
        session = viewModelScope.launch {
            accounts.quickConnect(server).collect {
                if (it is QuickConnectState.SignedIn) onSignedIn(it.account) else _state.value = it
            }
        }
    }

    /** The screen shows again: a new code, unless the code had already ended. */
    fun resume() {
        val ended =
            _state.value is QuickConnectState.Expired || _state.value is QuickConnectState.Failed
        if (session?.isActive != true && !ended) start()
    }

    /** The screen is hidden (app in the background): stops asking the server. */
    fun pause() {
        session?.cancel()
    }
}
