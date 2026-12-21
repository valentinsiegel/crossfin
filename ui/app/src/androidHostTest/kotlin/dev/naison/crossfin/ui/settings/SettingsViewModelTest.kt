package dev.naison.crossfin.ui.settings

import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.home.FakeHome
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.runQueued
import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.signin.FakeAccounts
import dev.naison.crossfin.ui.signin.SERVER
import dev.naison.crossfin.ui.update.FakeUpdater
import dev.naison.crossfin.ui.update.UpdateCheck
import dev.naison.crossfin.ui.update.UpdateWindow
import dev.naison.crossfin.ui.update.Updates
import dev.naison.crossfin.ui.update.release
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
    private val settings = FakeSettings()
    private val home = FakeHome().apply { librariesAnswer.complete(Outcome.Success(LIBRARIES)) }
    private val screensaver = FakeScreensaver(agesAnswer = Outcome.Success(listOf(0, 6, 12, 16, 18)))
    private var navigated: List<Screen>? = null

    private fun create(make: () -> SettingsViewModel) = newViewModel(make = make)

    @Test
    fun signOutOpensWhoIsWatchingOnTheSameServer() {
        val vm = create { SettingsViewModel(accounts, settings, home, screensaver, { navigated = it }, {}) }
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
        val vm = create { SettingsViewModel(accounts, settings, home, screensaver, { navigated = it }, {}) }
        vm.signOut()
        vm.confirmSignOut()
        runQueued()
        assertFalse(vm.state.value.askSignOut)
        assertTrue(vm.state.value.signOutFailed)
        assertNull(navigated)
    }

    @Test
    fun animationsShowTheSavedChoiceAndAChoiceIsSaved() {
        settings.animations.value = Animations.Minimal
        val vm = create { SettingsViewModel(accounts, settings, home, screensaver, {}, {}) }
        runQueued()
        assertEquals(Animations.Minimal, vm.state.value.animations)
        vm.pickAnimations()
        assertTrue(vm.state.value.pickAnimations)
        vm.chooseAnimations(Animations.Normal)
        runQueued()
        assertFalse(vm.state.value.pickAnimations)
        assertEquals(Animations.Normal, settings.animations.value)
        assertEquals(Animations.Normal, vm.state.value.animations)
    }

    @Test
    fun switchUserKeepsTheAccount() {
        val vm = create { SettingsViewModel(accounts, settings, home, screensaver, { navigated = it }, {}) }
        vm.switchUser()
        assertEquals(0, accounts.signOuts)
        assertEquals(listOf(Screen.Servers, Screen.Users(SERVER)), navigated)
    }

    @Test
    fun aScreensaverChangeIsSavedAndTheServerListsArrive() {
        val vm = create { SettingsViewModel(accounts, settings, home, screensaver, {}, {}) }
        runQueued()
        assertEquals(LIBRARIES, vm.state.value.libraries)
        assertEquals(listOf(0, 6, 12, 16, 18), vm.state.value.ages)
        assertEquals(12, vm.state.value.saver.maxAge)
        vm.openSaverWindow(SaverWindow.Age)
        assertEquals(SaverWindow.Age, vm.state.value.saverWindow)
        vm.changeScreensaver { it.copy(maxAge = null, logo = true) }
        vm.closeSaverWindow()
        runQueued()
        assertNull(vm.state.value.saverWindow)
        assertNull(settings.screensaver.value.maxAge)
        assertTrue(settings.screensaver.value.logo)
    }

    @Test
    fun aLibraryIsTurnedOffAndOnButTheLastOneUsedStaysOn() {
        val vm = create { SettingsViewModel(accounts, settings, home, screensaver, {}, {}) }
        runQueued()
        vm.toggleLibrary("films")
        runQueued()
        assertEquals(setOf("films"), settings.screensaver.value.excludedLibraries)
        vm.toggleLibrary("shows")
        runQueued()
        assertEquals("The last library used stays on", setOf("films"), settings.screensaver.value.excludedLibraries)
        vm.toggleLibrary("films")
        runQueued()
        assertEquals(emptySet<String>(), settings.screensaver.value.excludedLibraries)
    }

    @Test
    fun theLibrariesWindowWaitsForTheLibraries() {
        val waiting = FakeHome()
        val vm = create { SettingsViewModel(accounts, settings, waiting, screensaver, {}, {}) }
        runQueued()
        vm.openSaverWindow(SaverWindow.Libraries)
        runQueued()
        assertNull(vm.state.value.saverWindow)
        waiting.librariesAnswer.complete(Outcome.Success(LIBRARIES))
        runQueued()
        assertEquals(SaverWindow.Libraries, vm.state.value.saverWindow)
    }

    private fun about(updater: FakeUpdater?) = create {
        SettingsViewModel(accounts, settings, home, screensaver, {}, {}, updater?.let { newViewModel { Updates(it) } }, "0.2.50")
    }.also { runQueued() }

    @Test
    fun aboutShowsTheVersionsAndTheUpdateFound() {
        val vm = about(FakeUpdater(latestAnswer = Outcome.Success(release(51))).apply { automatic = false })
        assertEquals("0.2.50", vm.state.value.version)
        assertEquals("10.11.5", vm.state.value.serverVersion)
        assertEquals(UpdateCheck.Available(release(51)), vm.state.value.update?.check)
        vm.checkForUpdates()
        runQueued()
        assertEquals(UpdateWindow.Ask, vm.state.value.update?.window)
    }

    @Test
    fun aboutWithoutUpdatesShowsOnlyTheVersions() {
        val vm = about(null)
        assertEquals("0.2.50", vm.state.value.version)
        assertNull(vm.state.value.update)
    }

    @Test
    fun whatsNewShowsAtOnceAndItsChangesWhenTheyArrive() {
        val updater = FakeUpdater().apply { releaseAnswer = Outcome.Success(release(50, listOf("New Settings screen."))) }
        val vm = about(updater)
        vm.openWhatsNew()
        assertTrue(vm.state.value.whatsNew)
        runQueued()
        assertEquals(listOf("New Settings screen."), vm.state.value.update?.notes)
        vm.closeWhatsNew()
        assertFalse(vm.state.value.whatsNew)
    }
}

private val LIBRARIES = listOf(Library("films", "Films", LibraryKind.Movies), Library("shows", "Séries", LibraryKind.Shows))
