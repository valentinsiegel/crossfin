package dev.naison.crossfin.ui.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.QuickConnectState
import dev.naison.crossfin.core.Server
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class QuickConnectStep {
    /** Asking the server for a code. */
    Starting,

    /** Board SignQuick. */
    Waiting,

    /** Board SignQuickOk. */
    Accepted,

    /** Board SignQuickExpired. */
    Expired,

    /** Board SignQuickErr. */
    Failed,
}

/** [code]: the code as the server gives it, null before the server gave one. */
data class QuickConnectUiState(val step: QuickConnectStep = QuickConnectStep.Starting, val code: String? = null)

/** Boards SignQuick, SignQuickOk, SignQuickExpired, SignQuickErr. The polling stops with the screen. */
class QuickConnectViewModel(
    private val accounts: AccountRepository,
    private val server: Server,
    private val onSignedIn: () -> Unit,
) : ViewModel() {
    private val _state = MutableStateFlow(QuickConnectUiState())
    val state: StateFlow<QuickConnectUiState> = _state.asStateFlow()
    private var session: Job? = null

    init {
        start()
    }

    /** Asks for a code; also "Get a new code" and "Try again". */
    fun start() {
        session?.cancel()
        _state.value = QuickConnectUiState()
        session = viewModelScope.launch {
            accounts.quickConnect(server).collect {
                when (it) {
                    is QuickConnectState.Waiting -> _state.value = QuickConnectUiState(QuickConnectStep.Waiting, it.code)
                    is QuickConnectState.Accepted -> _state.value = QuickConnectUiState(QuickConnectStep.Accepted, it.code)
                    is QuickConnectState.Expired -> _state.value = QuickConnectUiState(QuickConnectStep.Expired, it.code)
                    is QuickConnectState.Failed -> _state.value = QuickConnectUiState(QuickConnectStep.Failed, it.code)
                    is QuickConnectState.SignedIn -> onSignedIn()
                }
            }
        }
    }
}
