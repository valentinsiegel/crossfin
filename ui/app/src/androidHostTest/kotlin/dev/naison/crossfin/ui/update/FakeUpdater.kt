package dev.naison.crossfin.ui.update

import dev.naison.crossfin.core.AppRelease
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Updater
import kotlinx.coroutines.CompletableDeferred

/**
 * [Updater] for tests, installed at [versionCode]. A download waits for [downloadAnswer] after
 * reporting [downloadProgress]; [installs] counts the installations, which answer [installAnswer].
 */
class FakeUpdater(
    override val versionCode: Int = 50,
    override val installsWithoutAsking: Boolean = true,
    var latestAnswer: Outcome<AppRelease> = Outcome.Success(release(50)),
) : Updater {
    override val versionName = "0.2.$versionCode"
    override var automatic = true
    override var announced = 0
    override var installing: Int? = null
    var mayInstall = true
    var releaseAnswer: Outcome<AppRelease> = Outcome.Failure(DataError.Unreachable)
    var downloadProgress = 42
    var downloadAnswer = CompletableDeferred<Outcome<Unit>>()
    var installAnswer = false
    var downloads = 0
    var installs = 0
    var settingsOpened = 0

    override fun changeAutomatic(automatic: Boolean) {
        this.automatic = automatic
    }

    override fun markAnnounced(versionCode: Int) {
        announced = versionCode
    }

    override fun markInstalling(versionCode: Int?) {
        installing = versionCode
    }

    override fun canInstall() = mayInstall

    override fun openInstallSettings() {
        settingsOpened++
    }

    override suspend fun latest() = latestAnswer

    override suspend fun installedRelease() = releaseAnswer

    override suspend fun download(release: AppRelease, progress: (Int) -> Unit): Outcome<Unit> {
        downloads++
        progress(downloadProgress)
        return downloadAnswer.await()
    }

    override suspend fun install(): Boolean {
        installs++
        return installAnswer
    }
}

fun release(code: Int, notes: List<String> = listOf("Faster start.")) =
    AppRelease(code, "0.2.$code", notes, "https://example.org/crossfin-0.2.$code.apk", 1)
