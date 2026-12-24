package dev.naison.crossfin.ui.update

import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.runQueued
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Update logic with a fake updater, on the main looper as in the app. */
@RunWith(RobolectricTestRunner::class)
class UpdatesTest {
    private fun create(updater: FakeUpdater) = newViewModel {
        Updates(updater)
    }
        .also { runQueued() }

    @Test
    fun sameVersionIsUpToDate() {
        val updates = create(FakeUpdater(latestAnswer = Outcome.Success(release(50))))
        assertEquals(UpdateCheck.UpToDate, updates.state.value.check)
        assertNull(updates.state.value.news)
    }

    @Test
    fun olderReleaseIsUpToDate() {
        val updates = create(FakeUpdater(latestAnswer = Outcome.Success(release(49))))
        assertEquals(UpdateCheck.UpToDate, updates.state.value.check)
    }

    @Test
    fun newerReleaseInstallsOnlyOnceTheAppIsInTheBackground() {
        val updater =
            FakeUpdater(latestAnswer = Outcome.Success(release(51))).apply { installAnswer = true }
        val updates = create(updater)
        assertEquals(UpdateCheck.Available(release(51)), updates.state.value.check)
        assertEquals(1, updater.downloads)
        updater.downloadAnswer.complete(Outcome.Success(Unit))
        runQueued()
        assertEquals(0, updater.installs)
        updates.onBackground()
        runQueued()
        assertEquals(1, updater.installs)
        assertEquals(51, updater.installing)
        // Automatic: nothing to announce.
        assertNull(updates.state.value.news)
    }

    @Test
    fun withoutAutomaticUpdatesHomeIsToldOncePerVersion() {
        val updater =
            FakeUpdater(latestAnswer = Outcome.Success(release(51))).apply { automatic = false }
        val updates = create(updater)
        assertEquals(UpdateNews.Ready("0.2.51", 51), updates.state.value.news)
        assertEquals(0, updater.downloads)
        // Told again until Home shows it.
        assertEquals(UpdateNews.Ready("0.2.51", 51), create(updater).state.value.news)
        updates.newsShown()
        assertNull(create(updater).state.value.news)
    }

    @Test
    fun versionSeenInSettingsIsNoLongerToldOnHome() {
        val updater =
            FakeUpdater(latestAnswer = Outcome.Success(release(51))).apply { automatic = false }
        val updates = create(updater)
        updates.check()
        assertEquals(UpdateWindow.Ask, updates.state.value.window)
        assertNull(updates.state.value.news)
        assertEquals(51, updater.announced)
    }

    @Test
    fun versionFoundAfterAnUpdateIsToldAtTheNextLaunch() {
        val updater =
            FakeUpdater(versionCode = 51, latestAnswer = Outcome.Success(release(52))).apply {
                automatic = false
                installing = 51
            }
        val updates = create(updater)
        assertEquals(UpdateNews.Updated("0.2.51"), updates.state.value.news)
        updates.newsShown()
        assertEquals(UpdateNews.Ready("0.2.52", 52), create(updater).state.value.news)
    }

    @Test
    fun tvThatAsksOrNoPermissionIsNotAutomatic() {
        val asks =
            FakeUpdater(installsWithoutAsking = false, latestAnswer = Outcome.Success(release(51)))
        assertEquals(UpdateNews.Ready("0.2.51", 51), create(asks).state.value.news)
        val forbidden =
            FakeUpdater(latestAnswer = Outcome.Success(release(51))).apply { mayInstall = false }
        assertEquals(UpdateNews.Ready("0.2.51", 51), create(forbidden).state.value.news)
        assertEquals(0, asks.downloads + forbidden.downloads)
        val updates = create(asks)
        assertEquals(false, updates.state.value.canBeAutomatic)
        updates.toggleAutomatic()
        assertEquals(false, updates.state.value.automatic)
    }

    @Test
    fun firstLaunchAfterAnUpdateTellsHome() {
        val updater = FakeUpdater(versionCode = 51).apply { installing = 51 }
        assertEquals(UpdateNews.Updated("0.2.51"), create(updater).state.value.news)
        assertEquals(0, updater.installing)
        assertNull(create(updater).state.value.news)
    }

    @Test
    fun installThatDidNotHappenTellsNothing() {
        val updater = FakeUpdater(versionCode = 50).apply { installing = 51 }
        assertNull(create(updater).state.value.news)
    }

    @Test
    fun checkFailureShowsNotCheckedAndAToast() {
        val updater = FakeUpdater(latestAnswer = Outcome.Failure(DataError.Unreachable))
        val updates = create(updater)
        // At launch: no toast.
        assertEquals(UpdateCheck.NotChecked, updates.state.value.check)
        assertNull(updates.state.value.failure)
        updates.check()
        runQueued()
        assertEquals(UpdateCheck.NotChecked, updates.state.value.check)
        assertEquals(UpdateFailure.Check, updates.state.value.failure)
        updater.latestAnswer = Outcome.Success(release(51))
        updates.failureShown()
        updates.check()
        runQueued()
        assertEquals(UpdateCheck.Available(release(51)), updates.state.value.check)
        assertNull(updates.state.value.failure)
    }

    @Test
    fun updateNowShowsTheDownloadThenInstalls() {
        val updater =
            FakeUpdater(latestAnswer = Outcome.Success(release(51))).apply { automatic = false }
        val updates = create(updater)
        updates.check()
        assertEquals(UpdateWindow.Ask, updates.state.value.window)
        updates.updateNow()
        runQueued()
        assertEquals(UpdateWindow.Download, updates.state.value.window)
        assertEquals(42, updates.state.value.progress)
        updater.downloadAnswer.complete(Outcome.Success(Unit))
        runQueued()
        assertEquals(1, updater.installs)
        // The TV refused it.
        assertNull(updates.state.value.window)
        assertEquals(UpdateFailure.Install, updates.state.value.failure)
        assertEquals(0, updater.installing)
    }

    @Test
    fun updateNowUsesTheDownloadRunningInTheBackground() {
        val updater = FakeUpdater(latestAnswer = Outcome.Success(release(51)))
        val updates = create(updater)
        updates.check()
        updates.updateNow()
        runQueued()
        assertEquals(1, updater.downloads)
        updater.downloadAnswer.complete(Outcome.Success(Unit))
        runQueued()
        assertEquals(1, updater.installs)
    }

    @Test
    fun failedDownloadShowsTheCheckToast() {
        val updater =
            FakeUpdater(latestAnswer = Outcome.Success(release(51))).apply { automatic = false }
        val updates = create(updater)
        updates.check()
        updates.updateNow()
        updater.downloadAnswer.complete(Outcome.Failure(DataError.Unreachable))
        runQueued()
        assertNull(updates.state.value.window)
        assertEquals(UpdateFailure.Check, updates.state.value.failure)
        assertEquals(0, updater.installs)
    }

    @Test
    fun cancelStopsTheDownload() {
        val updater =
            FakeUpdater(latestAnswer = Outcome.Success(release(51))).apply { automatic = false }
        val updates = create(updater)
        updates.check()
        updates.updateNow()
        runQueued()
        updates.closeWindow()
        updater.downloadAnswer.complete(Outcome.Success(Unit))
        runQueued()
        assertNull(updates.state.value.window)
        assertNull(updates.state.value.failure)
        assertEquals(0, updater.installs)
    }

    @Test
    fun withoutPermissionTheTvSettingsOpenAndTheUpdateGoesOnAfter() {
        val updater =
            FakeUpdater(latestAnswer = Outcome.Success(release(51))).apply { mayInstall = false }
        val updates = create(updater)
        updates.check()
        updates.updateNow()
        assertEquals(UpdateWindow.Permission, updates.state.value.window)
        updates.openInstallSettings()
        assertEquals(1, updater.settingsOpened)
        updates.onBackground()
        updates.onForeground()
        assertEquals(UpdateWindow.Permission, updates.state.value.window)
        updater.mayInstall = true
        updates.onBackground()
        updates.onForeground()
        runQueued()
        assertEquals(UpdateWindow.Download, updates.state.value.window)
        assertEquals(1, updater.downloads)
    }

    @Test
    fun automaticIsKept() {
        val updater = FakeUpdater()
        val updates = create(updater)
        updates.toggleAutomatic()
        assertEquals(false, updater.automatic)
        assertEquals(false, updates.state.value.automatic)
    }

    @Test
    fun notesOfTheInstalledVersion() {
        val updater =
            FakeUpdater().apply {
                releaseAnswer = Outcome.Success(release(50, listOf("New Settings screen.")))
            }
        val updates = create(updater)
        updates.loadNotes()
        runQueued()
        assertEquals(listOf("New Settings screen."), updates.state.value.notes)
    }
}
