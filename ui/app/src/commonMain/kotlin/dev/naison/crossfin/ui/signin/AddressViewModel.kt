package dev.naison.crossfin.ui.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.ConnectResult
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.isValidServerAddress
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Line under the address field. */
sealed interface AddressMessage {
    /** Board SignAddrBad. */
    data object Invalid : AddressMessage

    /** Board SignAddrErr: nothing answered at [address]; [tried] in the order tried. */
    data class NotFound(val address: String, val tried: List<String>) : AddressMessage
}

data class AddressUiState(
    val address: String = "",
    val message: AddressMessage? = null,
    val connecting: Boolean = false,
) {
    /** Board SignAddr: Connect is greyed out until the address is valid. */
    val canConnect: Boolean
        get() = isValidServerAddress(address)
}

/** Boards SignAddr, SignAddrKb, SignAddrBad, SignAddrWait, SignAddrErr. */
@AssistedInject
class AddressViewModel(
    private val accounts: AccountRepository,
    @Assisted private val onFound: (Server) -> Unit,
) : ViewModel() {
    @AssistedFactory
    fun interface Factory {
        fun create(onFound: (Server) -> Unit): AddressViewModel
    }

    private val _state = MutableStateFlow(AddressUiState())
    val state: StateFlow<AddressUiState> = _state.asStateFlow()
    private var connection: Job? = null

    fun onAddressChange(address: String) = _state.update { it.copy(address = address) }

    /** The keyboard closed: checks the address (HandSign). An error for the same address stays. */
    fun check() = _state.update { s ->
        val message =
            when {
                s.address.isBlank() -> null
                !s.canConnect -> AddressMessage.Invalid
                else -> (s.message as? AddressMessage.NotFound)?.takeIf { it.address == s.address }
            }
        s.copy(message = message)
    }

    fun connect() {
        val address = _state.value.address
        if (!isValidServerAddress(address) || connection?.isActive == true) return
        _state.update { it.copy(connecting = true, message = null) }
        connection = viewModelScope.launch {
            val result = accounts.connect(address)
            ensureActive() // Cancel came first: the result is dropped.
            _state.update { it.copy(connecting = false) }
            when (result) {
                is ConnectResult.Found -> onFound(result.server)
                is ConnectResult.NotFound ->
                    _state.update {
                        it.copy(message = AddressMessage.NotFound(address, result.triedAddresses))
                    }
            }
        }
    }

    fun cancel() {
        connection?.cancel()
        _state.update { it.copy(connecting = false) }
    }
}
