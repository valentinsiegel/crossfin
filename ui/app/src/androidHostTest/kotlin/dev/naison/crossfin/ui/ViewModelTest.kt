package dev.naison.crossfin.ui

import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.naison.crossfin.core.ConnectResult
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.QuickConnectState
import dev.naison.crossfin.core.User
import dev.naison.crossfin.ui.signin.AddressMessage
import dev.naison.crossfin.ui.signin.AddressViewModel
import dev.naison.crossfin.ui.signin.PasswordViewModel
import dev.naison.crossfin.ui.signin.QuickConnectStep
import dev.naison.crossfin.ui.signin.QuickConnectViewModel
import dev.naison.crossfin.ui.signin.SignInError
import dev.naison.crossfin.ui.signin.UsersUiState
import dev.naison.crossfin.ui.signin.UsersViewModel
import dev.naison.crossfin.ui.start.StartViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** View models with a fake repository. They run on the main looper, as in the app. */
@RunWith(RobolectricTestRunner::class)
class ViewModelTest {
    private val accounts = FakeAccounts()
    private val store = ViewModelStore()

    private inline fun <reified VM : ViewModel> create(noinline make: () -> VM): VM =
        ViewModelProvider.create(store, viewModelFactory { initializer { make() } })[VM::class]

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun addressIsCheckedWhenTheKeyboardCloses() {
        val vm = create { AddressViewModel(accounts) {} }
        vm.onAddressChange("home server")
        assertFalse(vm.state.value.canConnect)
        assertNull(vm.state.value.message)
        vm.check()
        assertEquals(AddressMessage.Invalid, vm.state.value.message)
        vm.onAddressChange("192.168.1.20")
        assertTrue(vm.state.value.canConnect)
        vm.check()
        assertNull(vm.state.value.message)
        vm.onAddressChange("")
        vm.check()
        assertNull(vm.state.value.message)
    }

    @Test
    fun addressNotFoundListsTheAddressesTried() {
        val vm = create { AddressViewModel(accounts) {} }
        vm.onAddressChange("192.168.1.20")
        vm.connect()
        assertTrue(vm.state.value.connecting)
        accounts.connectAnswer.complete(ConnectResult.NotFound(listOf("https://192.168.1.20", "http://192.168.1.20:8096")))
        idle()
        assertFalse(vm.state.value.connecting)
        assertEquals(AddressMessage.NotFound("192.168.1.20", listOf("https://192.168.1.20", "http://192.168.1.20:8096")), vm.state.value.message)
        vm.check()
        assertTrue("same address: the error stays", vm.state.value.message is AddressMessage.NotFound)
    }

    @Test
    fun addressFoundOpensTheServer() {
        var found: Any? = null
        val vm = create { AddressViewModel(accounts) { found = it } }
        vm.onAddressChange("192.168.1.20")
        vm.connect()
        accounts.connectAnswer.complete(ConnectResult.Found(SERVER))
        idle()
        assertEquals(SERVER, found)
    }

    @Test
    fun cancelStopsConnecting() {
        var found = false
        val vm = create { AddressViewModel(accounts) { found = true } }
        vm.onAddressChange("192.168.1.20")
        vm.connect()
        idle()
        vm.cancel()
        idle()
        assertEquals(1, accounts.cancelled)
        assertFalse(vm.state.value.connecting)
        accounts.connectAnswer.complete(ConnectResult.Found(SERVER))
        idle()
        assertFalse(found)
    }

    @Test
    fun wrongPasswordAndBlockedAccount() {
        val vm = create { PasswordViewModel(accounts, SERVER, "Alex", expired = false) {} }
        vm.onPasswordChange("nope")
        vm.signIn()
        accounts.signInAnswer.complete(Outcome.Failure(DataError.Unauthorized))
        idle()
        assertEquals(SignInError.WrongPassword, vm.state.value.error)
        assertEquals("", vm.state.value.password)

        accounts.signInAnswer = CompletableDeferred(Outcome.Failure(DataError.Forbidden))
        vm.signIn()
        idle()
        assertEquals(SignInError.Blocked, vm.state.value.error)
        assertFalse(vm.state.value.unreachable)
    }

    @Test
    fun emptyPasswordIsAllowedButNotAnEmptyUsername() {
        var signedIn = false
        val vm = create { PasswordViewModel(accounts, SERVER, null, expired = false) { signedIn = true } }
        assertFalse(vm.state.value.canSignIn)
        vm.signIn()
        assertTrue(accounts.signIns.isEmpty())
        vm.onUserNameChange("sam")
        vm.signIn()
        accounts.signInAnswer.complete(Outcome.Success(ACCOUNT))
        idle()
        assertEquals("", accounts.signIns.single().third)
        assertTrue(signedIn)
    }

    @Test
    fun cancelStopsSigningIn() {
        var signedIn = false
        val vm = create { PasswordViewModel(accounts, SERVER, "Alex", expired = false) { signedIn = true } }
        vm.signIn()
        idle()
        assertTrue(vm.state.value.signingIn)
        vm.cancel()
        idle()
        assertEquals(1, accounts.cancelled)
        assertFalse(vm.state.value.signingIn)
        accounts.signInAnswer.complete(Outcome.Success(ACCOUNT))
        idle()
        assertFalse(signedIn)
    }

    @Test
    fun serverUnreachableWhileSigningIn() {
        val vm = create { PasswordViewModel(accounts, SERVER, "Alex", expired = false) {} }
        vm.signIn()
        accounts.signInAnswer.complete(Outcome.Failure(DataError.Unreachable))
        idle()
        assertTrue(vm.state.value.unreachable)
    }

    @Test
    fun quickConnectTurnedOff() {
        accounts.quickConnectEnabled = Outcome.Success(false)
        val vm = create { PasswordViewModel(accounts, SERVER, "Alex", expired = true) {} }
        idle()
        assertFalse(vm.state.value.quickConnect)
        assertTrue(vm.state.value.expired)
    }

    @Test
    fun usersEmptyOrUnreachable() {
        val empty = create { UsersViewModel(accounts, SERVER) }
        idle()
        assertEquals(UsersUiState.Loaded(emptyList()), empty.state.value)

        accounts.usersAnswer = Outcome.Failure(DataError.Unreachable)
        empty.load()
        idle()
        assertEquals(UsersUiState.Unreachable, empty.state.value)

        accounts.usersAnswer = Outcome.Success(listOf(User("1", "Alex")))
        empty.load()
        idle()
        assertEquals(UsersUiState.Loaded(listOf(User("1", "Alex"))), empty.state.value)
    }

    @Test
    fun quickConnectExpiresThenGivesANewCode() {
        accounts.quickConnectFlows += flowOf(QuickConnectState.Waiting("111111"), QuickConnectState.Expired("111111"))
        accounts.quickConnectFlows += flowOf(QuickConnectState.Waiting("222222"))
        val vm = create { QuickConnectViewModel(accounts, SERVER) {} }
        idle()
        assertEquals(QuickConnectStep.Expired, vm.state.value.step)
        assertEquals("111111", vm.state.value.code)
        vm.start()
        idle()
        assertEquals(QuickConnectStep.Waiting, vm.state.value.step)
        assertEquals("222222", vm.state.value.code)
    }

    @Test
    fun quickConnectFailsThenSignsIn() {
        var signedIn = false
        accounts.quickConnectFlows += flowOf(QuickConnectState.Failed(null, DataError.Unreachable))
        accounts.quickConnectFlows += flowOf(QuickConnectState.Waiting("1"), QuickConnectState.Accepted("1"), QuickConnectState.SignedIn(ACCOUNT))
        val vm = create { QuickConnectViewModel(accounts, SERVER) { signedIn = true } }
        idle()
        assertEquals(QuickConnectStep.Failed, vm.state.value.step)
        vm.start()
        idle()
        assertTrue(signedIn)
    }

    @Test
    fun leavingQuickConnectStopsThePolling() {
        var stopped = false
        accounts.quickConnectFlows += flow {
            emit(QuickConnectState.Waiting("1"))
            try {
                awaitCancellation()
            } finally {
                stopped = true
            }
        }
        create { QuickConnectViewModel(accounts, SERVER) {} }
        idle()
        assertFalse(stopped)
        store.clear()
        idle()
        assertTrue(stopped)
    }

    @Test
    fun startWithoutAccountOpensTheServers() = assertStart(listOf(Screen.Servers))

    @Test
    fun startWithAValidAccountOpensHome() {
        accounts.last = ACCOUNT
        assertStart(listOf(Screen.Home))
    }

    @Test
    fun startWithAnEndedSignInOpensThePasswordForm() {
        accounts.last = ACCOUNT
        accounts.openAnswer = Outcome.Failure(DataError.Unauthorized)
        assertStart(listOf(Screen.Servers, Screen.Users(SERVER), Screen.Password(SERVER, "Alex", expired = true)))
    }

    @Test
    fun startWithTheServerUnreachableShowsTheErrorThenRetries() {
        accounts.last = ACCOUNT
        accounts.openAnswer = Outcome.Failure(DataError.Unreachable)
        var screens: List<Screen>? = null
        val vm = create { StartViewModel(accounts, { screens = it }) }
        idle()
        assertTrue(vm.unreachable.value)
        assertNull(screens)
        accounts.openAnswer = Outcome.Success(Unit)
        vm.restore()
        idle()
        assertFalse(vm.unreachable.value)
        assertEquals(listOf(Screen.Home), screens)
    }

    private fun assertStart(expected: List<Screen>) {
        var screens: List<Screen>? = null
        create { StartViewModel(accounts, { screens = it }) }
        idle()
        assertEquals(expected, screens)
    }
}
