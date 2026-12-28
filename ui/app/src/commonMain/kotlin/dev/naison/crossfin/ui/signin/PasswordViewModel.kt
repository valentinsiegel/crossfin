package dev.naison.crossfin.ui.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.Server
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

/** Sign in refused (HandSign). */
enum class SignInError {
    /** 401: board SignPassWrong. */
    WrongPassword,

    /** 403: board SignBlocked. */
    Blocked,
}

/**
 * [askUserName]: the username field shows ("Another account"). [expired]: board SignExpired.
 * [quickConnect]: false when the server has Quick Connect turned off (board SignQcOff).
 * [unreachable]: board ShErr1 in place of the form.
 */
data class PasswordUiState(
    val userName: String,
    val askUserName: Boolean,
    val expired: Boolean = false,
    val password: Secret = Secret(""),
    val passwordShown: Boolean = false,
    val signingIn: Boolean = false,
    val error: SignInError? = null,
    val quickConnect: Boolean = true,
    val unreachable: Boolean = false,
) {
    /** Sign in is greyed out until the username is filled in; an empty password is allowed. */
    val canSignIn: Boolean
        get() = userName.isNotBlank()
}

/** Password forms: boards SignPass…, SignCredEmpty, SignCred, SignQcOff, SignExpired. */
@AssistedInject
class PasswordViewModel(
    private val accounts: AccountRepository,
    @Assisted private val server: Server,
    @Assisted userName: String?,
    @Assisted expired: Boolean,
    @Assisted private val onSignedIn: (Account) -> Unit,
) : ViewModel() {
    @AssistedFactory
    fun interface Factory {
        fun create(
            server: Server,
            userName: String?,
            expired: Boolean,
            onSignedIn: (Account) -> Unit,
        ): PasswordViewModel
    }

    private val _state =
        MutableStateFlow(
            PasswordUiState(userName.orEmpty(), askUserName = userName == null, expired = expired),
        )
    val state: StateFlow<PasswordUiState> = _state.asStateFlow()
    private var signIn: Job? = null

    init {
        viewModelScope.launch {
            when (val enabled = accounts.isQuickConnectEnabled(server)) {
                is Outcome.Success -> _state.update { it.copy(quickConnect = enabled.value) }
                // No answer: Quick Connect is not offered.
                is Outcome.Failure -> Unit
            }
        }
    }

    fun onUserNameChange(userName: String) = _state.update { it.copy(userName = userName) }

    fun onPasswordChange(password: Secret) = _state.update { it.copy(password = password) }

    fun onPasswordShownChange(shown: Boolean) = _state.update { it.copy(passwordShown = shown) }

    fun signIn() {
        val s = _state.value
        if (!s.canSignIn || signIn?.isActive == true) return
        _state.update { it.copy(signingIn = true, error = null, unreachable = false) }
        signIn = viewModelScope.launch {
            // A keyboard or a paste adds spaces around the text; the server refuses it with them.
            val password = Secret(s.password.reveal().trim())
            val result = accounts.signIn(server, s.userName.trim(), password)
            ensureActive() // Cancel came first: the result is dropped.
            _state.update { it.copy(signingIn = false) }
            when (result) {
                is Outcome.Success -> onSignedIn(result.value)
                is Outcome.Failure ->
                    _state.update {
                        when (result.error) {
                            DataError.Unauthorized ->
                                it.copy(error = SignInError.WrongPassword, password = Secret(""))
                            DataError.Forbidden ->
                                it.copy(error = SignInError.Blocked, password = Secret(""))
                            DataError.Unreachable,
                            DataError.NotFound,
                            DataError.Unexpected -> it.copy(unreachable = true)
                        }
                    }
            }
        }
    }

    fun cancel() {
        signIn?.cancel()
        _state.update { it.copy(signingIn = false) }
    }
}
