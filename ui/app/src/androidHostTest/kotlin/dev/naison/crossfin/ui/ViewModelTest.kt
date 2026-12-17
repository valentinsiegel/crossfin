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
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.User
import dev.naison.crossfin.ui.signin.AddressMessage
import dev.naison.crossfin.ui.signin.AddressViewModel
import dev.naison.crossfin.ui.signin.PasswordViewModel
import dev.naison.crossfin.ui.signin.QuickConnectViewModel
import dev.naison.crossfin.ui.signin.ENTER_ADDRESS
import dev.naison.crossfin.ui.signin.SEARCH_AGAIN
import dev.naison.crossfin.ui.signin.ServersViewModel
import dev.naison.crossfin.ui.signin.SignInError
import dev.naison.crossfin.ui.signin.UserTile
import dev.naison.crossfin.ui.signin.focusTarget
import dev.naison.crossfin.ui.signin.UsersUiState
import dev.naison.crossfin.ui.signin.UsersViewModel
import dev.naison.crossfin.ui.start.StartViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.emptyFlow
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

    /** As a network answer does: the waiting call resumes later on the main thread, after what is already queued there. */
    private fun onNetworkThread(block: () -> Unit) = Thread(block).run {
        start()
        join()
    }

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
    fun aSecondSignInWhileOneRunsIsIgnored() {
        val vm = create { PasswordViewModel(accounts, SERVER, "Alex", expired = false) {} }
        vm.signIn()
        vm.signIn()
        idle()
        assertEquals(1, accounts.signIns.size)
    }

    @Test
    fun aResultArrivingWithCancelDoesNotSignIn() {
        var signedIn = false
        val vm = create { PasswordViewModel(accounts, SERVER, "Alex", expired = false) { signedIn = true } }
        vm.signIn()
        idle()
        onNetworkThread { accounts.signInAnswer.complete(Outcome.Success(ACCOUNT)) }
        vm.cancel()
        idle()
        assertFalse(signedIn)
        assertFalse(vm.state.value.signingIn)
    }

    @Test
    fun aSecondConnectWhileOneRunsIsIgnoredAndALateResultAfterCancelIsDropped() {
        var found = false
        val vm = create { AddressViewModel(accounts) { found = true } }
        vm.onAddressChange("192.168.1.20")
        vm.connect()
        vm.connect()
        idle()
        onNetworkThread { accounts.connectAnswer.complete(ConnectResult.Found(SERVER)) }
        vm.cancel()
        idle()
        assertFalse(found)
        assertFalse(vm.state.value.connecting)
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
        val vm = users()
        idle()
        assertEquals(UsersUiState.Loaded(emptyList()), vm.state.value)

        accounts.usersAnswer = Outcome.Failure(DataError.Unreachable)
        vm.load()
        idle()
        assertEquals(UsersUiState.Unreachable, vm.state.value)

        accounts.usersAnswer = Outcome.Success(listOf(User("1", "Alex")))
        vm.load()
        idle()
        assertEquals(UsersUiState.Loaded(listOf(UserTile(User("1", "Alex")))), vm.state.value)
    }

    @Test
    fun usersMergesTheAccountsSavedForThisServer() {
        val sam = Account(SERVER, User("2", "Sam"))
        val alexSaved = Account(SERVER, User("1", "Alex"))
        val otherServer = Account(Server("other", "Other", "http://10.0.0.2:8096"), User("3", "Charlie"))
        accounts.saved = listOf(alexSaved, sam, otherServer)
        accounts.usersAnswer = Outcome.Success(listOf(User("1", "Alex"), User("4", "Dana")))
        val vm = users()
        idle()
        val expected = listOf(UserTile(User("1", "Alex"), alexSaved), UserTile(User("4", "Dana")), UserTile(sam.user, sam))
        assertEquals(UsersUiState.Loaded(expected), vm.state.value)
    }

    @Test
    fun usersShowsSavedAccountsWhenTheServerShowsNone() {
        accounts.saved = listOf(ACCOUNT)
        val vm = users()
        idle()
        assertEquals(UsersUiState.Loaded(listOf(UserTile(ACCOUNT.user, ACCOUNT))), vm.state.value)
    }

    @Test
    fun aSavedAccountOpensWithoutPassword() {
        var signedIn = false
        val vm = users(onSignedIn = { signedIn = true })
        vm.open(ACCOUNT)
        idle()
        assertEquals(listOf(ACCOUNT), accounts.opened)
        assertTrue(signedIn)
    }

    @Test
    fun aSavedAccountWhoseSignInEndedOpensThePasswordForm() {
        var expired: User? = null
        accounts.openAnswer = Outcome.Failure(DataError.Unauthorized)
        val vm = users(onExpired = { expired = it })
        vm.open(ACCOUNT)
        idle()
        assertEquals(ACCOUNT.user, expired)
    }

    @Test
    fun searchAgainForgetsTheEndOfTheLastSearchAndSkipsDuplicates() {
        val home = Server("1", "Home", "http://192.168.1.20:8096")
        accounts.searches += emptyFlow()
        accounts.searches += flow {
            emit(home)
            emit(home)
            awaitCancellation()
        }
        val vm = create { ServersViewModel(accounts) }
        idle()
        assertTrue(vm.state.value.searched)
        vm.search()
        idle()
        assertFalse("searching again", vm.state.value.searched)
        assertEquals(listOf(home), vm.state.value.servers)
    }

    @Test
    fun serversFocusFallsBackWhenItsTileIsGone() {
        // "Search again" was focused and a server answered: the tile is gone, focus the server.
        assertEquals("1", focusTarget(SEARCH_AGAIN, listOf("1"), none = false, serverFocused = true))
        assertEquals(ENTER_ADDRESS, focusTarget(SEARCH_AGAIN, emptyList(), none = false, serverFocused = false))
        assertEquals(SEARCH_AGAIN, focusTarget(SEARCH_AGAIN, emptyList(), none = true, serverFocused = false))
        // The first server found takes the focus once.
        assertEquals("1", focusTarget(ENTER_ADDRESS, listOf("1"), none = false, serverFocused = false))
        assertEquals(ENTER_ADDRESS, focusTarget(ENTER_ADDRESS, listOf("1"), none = false, serverFocused = true))
        assertEquals("2", focusTarget("2", listOf("1", "2"), none = false, serverFocused = true))
    }

    @Test
    fun quickConnectExpiresThenGivesANewCode() {
        accounts.quickConnectFlows += flowOf(QuickConnectState.Waiting("111111"), QuickConnectState.Expired("111111"))
        accounts.quickConnectFlows += flowOf(QuickConnectState.Waiting("222222"))
        val vm = create { QuickConnectViewModel(accounts, SERVER) {} }
        vm.resume()
        idle()
        assertEquals(QuickConnectState.Expired("111111"), vm.state.value)
        vm.resume()
        idle()
        assertEquals("an ended code stays until asked", QuickConnectState.Expired("111111"), vm.state.value)
        vm.start()
        idle()
        assertEquals(QuickConnectState.Waiting("222222"), vm.state.value)
    }

    @Test
    fun quickConnectFailsThenSignsIn() {
        var signedIn = false
        accounts.quickConnectFlows += flowOf(QuickConnectState.Failed(null, DataError.Unreachable))
        accounts.quickConnectFlows += flowOf(QuickConnectState.Waiting("1"), QuickConnectState.Accepted("1"), QuickConnectState.SignedIn(ACCOUNT))
        val vm = create { QuickConnectViewModel(accounts, SERVER) { signedIn = true } }
        vm.resume()
        idle()
        assertEquals(QuickConnectState.Failed(null, DataError.Unreachable), vm.state.value)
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
        create { QuickConnectViewModel(accounts, SERVER) {} }.resume()
        idle()
        assertFalse(stopped)
        store.clear()
        idle()
        assertTrue(stopped)
    }

    @Test
    fun quickConnectPausesInTheBackground() {
        var stopped = false
        val waiting = flow {
            emit(QuickConnectState.Waiting("1"))
            try {
                awaitCancellation()
            } finally {
                stopped = true
            }
        }
        accounts.quickConnectFlows += waiting
        accounts.quickConnectFlows += flowOf(QuickConnectState.Waiting("2"))
        val vm = create { QuickConnectViewModel(accounts, SERVER) {} }
        assertEquals("nothing asked before the screen shows", 2, accounts.quickConnectFlows.size)
        vm.resume()
        idle()
        vm.pause()
        idle()
        assertTrue(stopped)
        vm.resume()
        idle()
        assertEquals(QuickConnectState.Waiting("2"), vm.state.value)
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

    private fun users(onSignedIn: () -> Unit = {}, onExpired: (User) -> Unit = {}) =
        create { UsersViewModel(accounts, SERVER, onSignedIn, onExpired) }

    private fun assertStart(expected: List<Screen>) {
        var screens: List<Screen>? = null
        create { StartViewModel(accounts, { screens = it }) }
        idle()
        assertEquals(expected, screens)
    }
}
