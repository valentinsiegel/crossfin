package dev.naison.crossfin.ui.settings

import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.runQueued
import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.signin.FakeAccounts
import dev.naison.crossfin.ui.signin.SERVER
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Settings view model with fake repositories, on the main looper as in the app. */
@RunWith(RobolectricTestRunner::class)
class SettingsViewModelTest {
    private val accounts = FakeAccounts().apply { currentAccount.value = ACCOUNT }
    private var navigated: List<Screen>? = null

    private fun create(make: () -> SettingsViewModel) = newViewModel(make = make)

    @Test
    fun signOutOpensWhoIsWatchingOnTheSameServer() {
        val vm = create { SettingsViewModel(accounts, { navigated = it }, {}) }
        assertEquals("Alex", vm.state.value.userName)
        vm.signOut()
        assertTrue(vm.state.value.askSignOut)
        vm.confirmSignOut()
        runQueued()
        assertEquals(1, accounts.signOuts)
        assertEquals(listOf(Screen.Servers, Screen.Users(SERVER)), navigated)
    }

    @Test
    fun signOutFailureShowsAToast() {
        accounts.signOutAnswer = Outcome.Failure(DataError.Unreachable)
        val vm = create { SettingsViewModel(accounts, { navigated = it }, {}) }
        vm.signOut()
        vm.confirmSignOut()
        runQueued()
        assertFalse(vm.state.value.askSignOut)
        assertTrue(vm.state.value.signOutFailed)
        assertNull(navigated)
    }

    @Test
    fun switchUserKeepsTheAccount() {
        val vm = create { SettingsViewModel(accounts, { navigated = it }, {}) }
        vm.switchUser()
        assertEquals(0, accounts.signOuts)
        assertEquals(listOf(Screen.Servers, Screen.Users(SERVER)), navigated)
    }
}
