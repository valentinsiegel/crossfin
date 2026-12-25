package dev.naison.crossfin.ui.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AppRelease
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Updater
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What "Check for updates" shows (boards SetAbout, SetAboutChecking, SetAboutFound, SetAboutFail).
 */
sealed interface UpdateCheck {
    data object NotChecked : UpdateCheck

    data object Checking : UpdateCheck

    data object UpToDate : UpdateCheck

    data class Available(val release: AppRelease) : UpdateCheck
}

/** The windows of an update: SetAboutAsk, SetAboutDownload, SetAboutPerm. */
enum class UpdateWindow {
    Ask,
    Download,
    Permission,
}

/**
 * A toast in Settings: "Can't check for updates" (also for a failed download), "Can't install the
 * update".
 */
enum class UpdateFailure {
    Check,
    Install,
}

/** A toast on Home: HoUpdated, HoUpdateReady. */
sealed interface UpdateNews {
    val versionName: String

    data class Updated(override val versionName: String) : UpdateNews

    data class Ready(override val versionName: String, val versionCode: Int) : UpdateNews
}

/**
 * [automatic]: "Update automatically". [canBeAutomatic]: false on a TV that asks to confirm every
 * install, where [automatic] stays off (board SetAboutNoAuto). [progress]: of the download, from 0
 * to 100. [failure], [news]: a toast to show once. [notes]: the changes of the installed version,
 * null until they arrive.
 */
data class UpdateState(
    val check: UpdateCheck = UpdateCheck.NotChecked,
    val automatic: Boolean = true,
    val canBeAutomatic: Boolean = true,
    val window: UpdateWindow? = null,
    val progress: Int = 0,
    val failure: UpdateFailure? = null,
    val news: UpdateNews? = null,
    val notes: List<String>? = null,
)

/**
 * The app's updates, for the activity's life. At launch: checks for a newer release. With "Update
 * automatically" on a TV that installs without asking, it downloads it and installs it once
 * Crossfin is in the background; else it tells Home, once per version. After an update installed by
 * the app, the first launch tells Home.
 */
class Updates(private val updater: Updater) : ViewModel() {
    private val _state =
        MutableStateFlow(
            UpdateState(
                automatic = updater.automatic && updater.installsWithoutAsking,
                canBeAutomatic = updater.installsWithoutAsking,
            ),
        )
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private var updating: Job? = null
    private var download: Deferred<Boolean>? = null
    private var downloaded: AppRelease? = null
    private var loadingNotes: Job? = null
    private var inFront = true

    init {
        val installing = updater.installing
        if (installing != null) {
            updater.markInstalling(null)
            if (installing == updater.versionCode)
                _state.update { it.copy(news = UpdateNews.Updated(updater.versionName)) }
        }
        viewModelScope.launch { checkAtLaunch() }
    }

    /**
     * "Check for updates": checks, or opens SetAboutAsk for the version found, which Home then no
     * longer tells.
     */
    fun check() {
        when (_state.value.check) {
            is UpdateCheck.Available -> {
                if (_state.value.news is UpdateNews.Ready) newsShown()
                _state.update { it.copy(window = UpdateWindow.Ask) }
            }
            UpdateCheck.Checking -> {}
            UpdateCheck.NotChecked,
            UpdateCheck.UpToDate -> viewModelScope.launch { latest(toast = true) }
        }
    }

    /** "Update now": downloads and installs, after the TV's permission (SetAboutPerm). */
    fun updateNow() {
        val release = (_state.value.check as? UpdateCheck.Available)?.release ?: return
        if (!updater.canInstall())
            return _state.update { it.copy(window = UpdateWindow.Permission) }
        if (updating?.isActive == true) return
        _state.update {
            it.copy(
                window = UpdateWindow.Download,
                progress = if (downloaded == release) 100 else it.progress,
            )
        }
        updating = viewModelScope.launch {
            val failure =
                when {
                    !fetch(release) -> UpdateFailure.Check
                    !install(release) -> UpdateFailure.Install
                    else -> null
                }
            _state.update { it.copy(window = null, failure = failure) }
        }
    }

    /** Closes the window; Cancel or Back in SetAboutDownload also stops the download. */
    fun closeWindow() {
        if (_state.value.window == UpdateWindow.Download) {
            updating?.cancel()
            download?.cancel()
        }
        _state.update { it.copy(window = null) }
    }

    fun openInstallSettings() = updater.openInstallSettings()

    fun toggleAutomatic() {
        if (!_state.value.canBeAutomatic) return
        val on = !_state.value.automatic
        updater.changeAutomatic(on)
        _state.update { it.copy(automatic = on) }
    }

    /** The changes of the installed version, for "What's new" (SetAboutNew). */
    fun loadNotes() {
        if (_state.value.notes != null || loadingNotes?.isActive == true) return
        loadingNotes = viewModelScope.launch {
            when (val release = updater.installedRelease()) {
                is Outcome.Success -> _state.update { it.copy(notes = release.value.notes) }
                // The window stays without text; opening it again asks again.
                is Outcome.Failure -> Unit
            }
        }
    }

    fun failureShown() = _state.update { it.copy(failure = null) }

    /** Home showed [UpdateState.news]: "Version … is available" is told once per version. */
    fun newsShown() {
        (_state.value.news as? UpdateNews.Ready)?.let { updater.markAnnounced(it.versionCode) }
        _state.update { it.copy(news = null) }
    }

    /** Back from the TV's settings: the update goes on once Crossfin may install. */
    fun onForeground() {
        inFront = true
        if (_state.value.window == UpdateWindow.Permission && updater.canInstall()) updateNow()
    }

    fun onBackground() {
        inFront = false
        installInBackground()
    }

    private suspend fun checkAtLaunch() {
        val release = latest(toast = false) ?: return
        if (automatic()) {
            if (fetch(release)) installInBackground()
        } else if (updater.announced != release.versionCode) {
            _state.update {
                it.copy(
                    news = it.news ?: UpdateNews.Ready(release.versionName, release.versionCode),
                )
            }
        }
    }

    private fun automatic() = _state.value.automatic && updater.canInstall()

    /** The release newer than the installed version, or null. */
    private suspend fun latest(toast: Boolean): AppRelease? {
        _state.update { it.copy(check = UpdateCheck.Checking) }
        val release =
            when (val latest = updater.latest()) {
                is Outcome.Success -> latest.value
                is Outcome.Failure -> null
            }
        val newer = release?.takeIf { it.versionCode > updater.versionCode }
        _state.update {
            it.copy(
                check =
                    when {
                        newer != null -> UpdateCheck.Available(newer)
                        release != null -> UpdateCheck.UpToDate
                        else -> UpdateCheck.NotChecked
                    },
                failure = if (release == null && toast) UpdateFailure.Check else it.failure,
            )
        }
        return newer
    }

    /**
     * Downloads [release] once: a download running in the background is the one the window shows.
     */
    private suspend fun fetch(release: AppRelease): Boolean {
        if (downloaded == release) return true
        val running =
            download?.takeIf { it.isActive }
                ?: viewModelScope
                    .async {
                        _state.update { it.copy(progress = 0) }
                        updater.download(release) { percent ->
                            _state.update { it.copy(progress = percent) }
                        } is Outcome.Success
                    }
                    .also { download = it }
        return running.await().also { if (it) downloaded = release }
    }

    private suspend fun install(release: AppRelease): Boolean {
        updater.markInstalling(release.versionCode)
        return updater.install().also { done ->
            if (!done) {
                updater.markInstalling(null)
                downloaded = null
            }
        }
    }

    // Only with nothing open: an update the user started installs in front of them.
    private fun installInBackground() {
        val release = downloaded ?: return
        if (inFront || !automatic() || _state.value.window != null || updating?.isActive == true)
            return
        updating = viewModelScope.launch { install(release) }
    }
}
