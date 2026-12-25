package dev.naison.crossfin.ui.settings

import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.HomeRow
import dev.naison.crossfin.core.LanguageSettings
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PictureFit
import dev.naison.crossfin.core.PlaybackSettings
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
    private val screensaver =
        FakeScreensaver(agesAnswer = Outcome.Success(listOf(0, 6, 12, 16, 18)))
    private var navigated: List<Screen>? = null

    private fun create(make: () -> SettingsViewModel) = newViewModel(make = make)

    @Test
    fun signOutOpensWhoIsWatchingOnTheSameServer() {
        val vm = create {
            settingsViewModel(replace = { navigated = it })
        }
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
        val vm = create {
            settingsViewModel(replace = { navigated = it })
        }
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
        val vm = create { settingsViewModel() }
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
        val vm = create {
            settingsViewModel(replace = { navigated = it })
        }
        vm.switchUser()
        assertEquals(0, accounts.signOuts)
        assertEquals(listOf(Screen.Servers, Screen.Users(SERVER)), navigated)
    }

    @Test
    fun aScreensaverChangeIsSavedAndTheServerListsArrive() {
        val vm = create { settingsViewModel() }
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
        val vm = create { settingsViewModel() }
        runQueued()
        vm.toggleLibrary("films")
        runQueued()
        assertEquals(setOf("films"), settings.screensaver.value.excludedLibraries)
        vm.toggleLibrary("shows")
        runQueued()
        assertEquals(
            "The last library used stays on",
            setOf("films"),
            settings.screensaver.value.excludedLibraries,
        )
        vm.toggleLibrary("films")
        runQueued()
        assertEquals(emptySet<String>(), settings.screensaver.value.excludedLibraries)
    }

    @Test
    fun theLibrariesWindowWaitsForTheLibraries() {
        val waiting = FakeHome()
        val vm = create { settingsViewModel(waiting) }
        runQueued()
        vm.openSaverWindow(SaverWindow.Libraries)
        runQueued()
        assertNull(vm.state.value.saverWindow)
        waiting.librariesAnswer.complete(Outcome.Success(LIBRARIES))
        runQueued()
        assertEquals(SaverWindow.Libraries, vm.state.value.saverWindow)
    }

    private fun settingsViewModel(
        home: HomeRepository = this.home,
        replace: (List<Screen>) -> Unit = {},
        updates: Updates? = null,
        version: String = "",
        cache: ImageCache = FakeImageCache(0),
    ) =
        SettingsViewModel(
            accounts,
            settings,
            home,
            screensaver,
            cache,
            version,
            replace,
            {},
            updates,
            {},
        )

    private fun about(updater: FakeUpdater?) = create {
        settingsViewModel(
            updates = updater?.let { newViewModel { Updates(it) } },
            version = "0.2.50",
        )
    }
        .also { runQueued() }

    @Test
    fun aboutShowsTheVersionsAndTheUpdateFound() {
        val vm =
            about(
                FakeUpdater(latestAnswer = Outcome.Success(release(51))).apply {
                    automatic = false
                },
            )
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
        val updater =
            FakeUpdater().apply {
                releaseAnswer = Outcome.Success(release(50, listOf("New Settings screen.")))
            }
        val vm = about(updater)
        vm.openWhatsNew()
        assertTrue(vm.state.value.whatsNew)
        runQueued()
        assertEquals(listOf("New Settings screen."), vm.state.value.update?.notes)
        vm.closeWhatsNew()
        assertFalse(vm.state.value.whatsNew)
    }

    // Every other category (issue #53)

    private fun settings() = create {
        settingsViewModel()
    }
        .also { runQueued() }

    @Test
    fun aChoiceShowsTheSavedValueAndANewOneIsSaved() {
        settings.playback.value = PlaybackSettings(pictureFit = PictureFit.Stretch)
        val vm = settings()
        assertEquals(PictureFit.Stretch, vm.state.value.playback.pictureFit)
        vm.openWindow(SettingWindow.PictureFit)
        assertEquals(SettingWindow.PictureFit, vm.state.value.window)
        vm.changePlayback { it.copy(pictureFit = PictureFit.AutoCrop) }
        vm.closeWindow()
        runQueued()
        assertNull(vm.state.value.window)
        assertEquals(PictureFit.AutoCrop, vm.state.value.playback.pictureFit)
        assertEquals(PlaybackSettings(pictureFit = PictureFit.AutoCrop), settings.playback.value)
    }

    @Test
    fun theLanguagesComeFromTheServerAndAChangeGoesBack() {
        accounts.languagesAnswer = Outcome.Success(LanguageSettings(audio = "fre"))
        val vm = settings()
        assertEquals(LanguageSettings(audio = "fre"), vm.state.value.languages)
        vm.changeLanguages { it.copy(subtitles = "eng") }
        runQueued()
        val changed = LanguageSettings(audio = "fre", subtitles = "eng")
        assertEquals(changed, vm.state.value.languages)
        assertEquals(listOf(changed), accounts.languageChanges)
    }

    @Test
    fun aLanguageTheServerDoesNotTakeGoesBackToWhatItWas() {
        accounts.setLanguagesAnswer = Outcome.Failure(DataError.Unreachable)
        val vm = settings()
        vm.changeLanguages { it.copy(audio = "jpn") }
        runQueued()
        assertEquals(listOf(LanguageSettings(audio = "jpn")), accounts.languageChanges)
        assertEquals(LanguageSettings(), vm.state.value.languages)
    }

    @Test
    fun aLanguageChangeWaitsForTheLanguages() {
        accounts.languagesAnswer = Outcome.Failure(DataError.Unreachable)
        val vm = settings()
        accounts.languagesAnswer = Outcome.Success(LanguageSettings(audio = "fre"))
        vm.changeLanguages { it.copy(subtitles = "eng") }
        runQueued()
        val changed = LanguageSettings(audio = "fre", subtitles = "eng")
        assertEquals(changed, vm.state.value.languages)
        assertEquals(listOf(changed), accounts.languageChanges)
    }

    @Test
    fun aLanguageWindowWaitsForTheLanguages() {
        accounts.languagesAnswer = Outcome.Failure(DataError.Unreachable)
        val vm = settings()
        assertNull(vm.state.value.languages)
        vm.openWindow(SettingWindow.SubtitleLanguage)
        runQueued()
        assertNull("Without the languages, no window", vm.state.value.window)
        accounts.languagesAnswer = Outcome.Success(LanguageSettings(subtitles = "spa"))
        vm.openWindow(SettingWindow.SubtitleLanguage)
        runQueued()
        assertEquals(SettingWindow.SubtitleLanguage, vm.state.value.window)
        assertEquals("spa", vm.state.value.languages?.subtitles)
    }

    @Test
    fun theRowsWindowWaitsForTheLibraries() {
        val waiting = FakeHome()
        val vm = create {
            settingsViewModel(waiting)
        }
            .also { runQueued() }
        assertNull(vm.state.value.homeRows)
        vm.openWindow(SettingWindow.Rows)
        runQueued()
        assertNull(vm.state.value.window)
        waiting.librariesAnswer.complete(Outcome.Success(LIBRARIES))
        runQueued()
        assertEquals(SettingWindow.Rows, vm.state.value.window)
    }

    @Test
    fun aRowMovedOrHiddenKeepsTheWholeOrder() {
        val vm = settings()
        val continueWatching = HomeRow.CONTINUE_WATCHING
        val films = HomeRow.recentlyAdded("films")
        val shows = HomeRow.recentlyAdded("shows")
        assertEquals(
            listOf(HomeRow(continueWatching), HomeRow(films), HomeRow(shows)),
            vm.state.value.homeRows,
        )
        vm.moveRow(shows, -1)
        runQueued()
        assertEquals(
            listOf(HomeRow(continueWatching), HomeRow(shows), HomeRow(films)),
            settings.home.value.rows,
        )
        vm.moveRow(continueWatching, -1)
        vm.toggleRow(films)
        runQueued()
        assertEquals(
            "The first row stays first",
            listOf(HomeRow(continueWatching), HomeRow(shows), HomeRow(films, shown = false)),
            settings.home.value.rows,
        )
        assertEquals(settings.home.value.rows, vm.state.value.homeRows)
    }

    @Test
    fun clearImageCacheAsksFirstThenShowsTheSpaceLeft() {
        val cache = FakeImageCache(312_000_000)
        val vm = create {
            settingsViewModel(cache = cache)
        }
            .also { runQueued() }
        assertEquals(312_000_000L, vm.state.value.imageCacheUsed)
        vm.openWindow(SettingWindow.ClearImageCache)
        assertEquals(SettingWindow.ClearImageCache, vm.state.value.window)
        vm.clearImageCache()
        assertNull(vm.state.value.window)
        runQueued()
        assertEquals(1, cache.clears)
        assertEquals(0L, vm.state.value.imageCacheUsed)
    }
}

private class FakeImageCache(var size: Long) : ImageCache {
    var clears = 0

    override suspend fun used() = size

    override suspend fun clear() {
        clears++
        size = 0
    }
}

private val LIBRARIES =
    listOf(
        Library("films", "Films", LibraryKind.Movies),
        Library("shows", "Séries", LibraryKind.Shows),
    )
