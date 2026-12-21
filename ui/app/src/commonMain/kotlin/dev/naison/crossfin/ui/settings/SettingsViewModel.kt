package dev.naison.crossfin.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.ScreensaverRepository
import dev.naison.crossfin.core.ScreensaverSettings
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.update.UpdateState
import dev.naison.crossfin.ui.update.Updates
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The categories of Settings built so far, in their order. */
enum class SettingsPage { Display, Screensaver, Advanced, Account, About }

/** The windows of Settings › Screensaver: "Start after" (SetSaverStart), "Libraries" (SetDisplayLibs), "Age rating" (SetSaverAge). */
enum class SaverWindow { StartAfter, Libraries, Age }

/**
 * [page]: the category shown on the right. [pickAnimations]: the "Animations" window (board
 * SetAnimPick). [askSignOut]: the "Sign out?" window (board SetSignOutAsk). [signOutFailed]: the
 * toast "Can't sign out". [saver]: Settings › Screensaver; [libraries] and [ages] are the server's, null and
 * empty until they arrive; [saverWindow]: its window open. Settings › About: [version] installed, [serverVersion]
 * null until it arrives, [update] null in builds that do not update themselves, [whatsNew]: the "What's new"
 * window (board SetAboutNew). Settings › Advanced: [hdr], the HDR formats not on Auto; [hdrWindow], the "HDR formats"
 * window (board SetAdvHdr); [hdrPick], the format whose choices are open over it (board SetAdvHdrPick).
 */
data class SettingsUiState(
    val userName: String,
    val serverName: String,
    val page: SettingsPage = SettingsPage.Display,
    val animations: Animations = Animations.Normal,
    val pickAnimations: Boolean = false,
    val askSignOut: Boolean = false,
    val signOutFailed: Boolean = false,
    val saver: ScreensaverSettings = ScreensaverSettings(),
    val libraries: List<Library>? = null,
    val ages: List<Int> = emptyList(),
    val saverWindow: SaverWindow? = null,
    val version: String = "",
    val serverVersion: String? = null,
    val update: UpdateState? = null,
    val whatsNew: Boolean = false,
    val hdr: Map<HdrSetting, HdrChoice> = emptyMap(),
    val hdrWindow: Boolean = false,
    val hdrPick: HdrSetting? = null,
)

/** What the user can do in Settings. Default bodies do nothing, for screenshots. */
interface SettingsActions {
    fun showPage(page: SettingsPage) {}
    fun pickAnimations() {}
    fun chooseAnimations(animations: Animations) {}
    fun closeAnimations() {}
    fun switchUser() {}
    fun signOut() {}
    fun confirmSignOut() {}
    fun cancelSignOut() {}
    fun toastShown() {}
    fun changeScreensaver(change: (ScreensaverSettings) -> ScreensaverSettings) {}
    fun openSaverWindow(window: SaverWindow) {}
    fun closeSaverWindow() {}
    fun toggleLibrary(id: String) {}
    fun checkForUpdates() {}
    fun updateNow() {}
    fun closeUpdateWindow() {}
    fun openInstallSettings() {}
    fun toggleAutomaticUpdates() {}
    fun openWhatsNew() {}
    fun closeWhatsNew() {}
    fun updateToastShown() {}
    fun openHdr() {}
    fun closeHdr() {}
    fun pickHdr(format: HdrSetting) {}
    fun chooseHdr(format: HdrSetting, choice: HdrChoice) {}
    fun closeHdrPick() {}
    fun back() {}
}

/**
 * Settings › Display (board SetAnim), Settings › Screensaver (boards SetSaverStart, SetDisplayLibs,
 * SetSaverAge; a library is turned on or off in its window, the last one used stays on) and Settings › Account (boards SetAccount, SetSignOutAsk,
 * HandNew2). A choice applies at once and is kept on this device. "Switch user" and "Sign out" open
 * "Who's watching?" on the same server, through [replace]; after "Switch user" the account stays
 * saved on this TV. Settings › Advanced has "HDR formats" only (boards SetAdvHdr, SetAdvHdrPick). Settings › About
 * shows the installed [version] and [updates] (boards SetAbout…).
 */
class SettingsViewModel(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val home: HomeRepository,
    private val screensaver: ScreensaverRepository,
    private val replace: (List<Screen>) -> Unit,
    private val leave: () -> Unit,
    private val updates: Updates? = null,
    version: String = "",
) : ViewModel(), SettingsActions {
    private val account = accounts.currentAccount.value
    private val _state = MutableStateFlow(
        SettingsUiState(
            account?.user?.name.orEmpty(),
            account?.server?.name.orEmpty(),
            version = version,
        ),
    )
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()
    private var signingOut: Job? = null

    init {
        viewModelScope.launch { settings.animations.collect { value -> _state.update { it.copy(animations = value) } } }
        viewModelScope.launch { settings.screensaver.collect { value -> _state.update { it.copy(saver = value) } } }
        viewModelScope.launch { settings.hdr.collect { value -> _state.update { it.copy(hdr = value) } } }
        viewModelScope.launch { loadLibraries() }
        viewModelScope.launch { (screensaver.ages() as? Outcome.Success)?.let { ages -> _state.update { it.copy(ages = ages.value) } } }
        viewModelScope.launch { (accounts.serverVersion() as? Outcome.Success)?.let { version -> _state.update { it.copy(serverVersion = version.value) } } }
        if (updates != null) viewModelScope.launch { updates.state.collect { value -> _state.update { it.copy(update = value) } } }
    }

    override fun showPage(page: SettingsPage) = _state.update { it.copy(page = page) }

    override fun pickAnimations() = _state.update { it.copy(pickAnimations = true) }

    override fun chooseAnimations(animations: Animations) {
        _state.update { it.copy(animations = animations, pickAnimations = false) }
        viewModelScope.launch { settings.setAnimations(animations) }
    }

    override fun closeAnimations() = _state.update { it.copy(pickAnimations = false) }

    override fun changeScreensaver(change: (ScreensaverSettings) -> ScreensaverSettings) {
        val changed = change(_state.value.saver)
        _state.update { it.copy(saver = changed) }
        viewModelScope.launch { settings.setScreensaver(changed) }
    }

    // The libraries are needed to show the window: asked again if they had not arrived.
    override fun openSaverWindow(window: SaverWindow) {
        if (window != SaverWindow.Libraries || _state.value.libraries != null) return _state.update { it.copy(saverWindow = window) }
        viewModelScope.launch { if (loadLibraries()) _state.update { it.copy(saverWindow = window) } }
    }

    override fun closeSaverWindow() = _state.update { it.copy(saverWindow = null) }

    override fun toggleLibrary(id: String) = changeScreensaver { saver ->
        val excluded = saver.excludedLibraries.let { if (id in it) it - id else it + id }
        if (_state.value.libraries.orEmpty().none { it.id !in excluded }) saver else saver.copy(excludedLibraries = excluded)
    }

    override fun switchUser() = whoIsWatching()

    override fun signOut() = _state.update { it.copy(askSignOut = true) }

    override fun cancelSignOut() = _state.update { it.copy(askSignOut = false) }

    override fun confirmSignOut() {
        if (signingOut?.isActive == true) return
        signingOut = viewModelScope.launch {
            when (accounts.signOut()) {
                is Outcome.Success -> whoIsWatching()
                is Outcome.Failure -> _state.update { it.copy(askSignOut = false, signOutFailed = true) }
            }
        }
    }

    override fun toastShown() = _state.update { it.copy(signOutFailed = false) }

    override fun checkForUpdates() {
        updates?.check()
    }

    override fun updateNow() {
        updates?.updateNow()
    }

    override fun closeUpdateWindow() {
        updates?.closeWindow()
    }

    override fun openInstallSettings() {
        updates?.openInstallSettings()
    }

    override fun toggleAutomaticUpdates() {
        updates?.toggleAutomatic()
    }

    // The window shows at once; the changes come in when they arrive.
    override fun openWhatsNew() {
        updates?.loadNotes()
        _state.update { it.copy(whatsNew = true) }
    }

    override fun closeWhatsNew() = _state.update { it.copy(whatsNew = false) }

    override fun updateToastShown() {
        updates?.failureShown()
    }

    override fun openHdr() = _state.update { it.copy(hdrWindow = true) }

    override fun closeHdr() = _state.update { it.copy(hdrWindow = false, hdrPick = null) }

    override fun pickHdr(format: HdrSetting) = _state.update { it.copy(hdrPick = format) }

    // OK on a choice applies it and closes the top window only (HandKeys, "Window over a window").
    override fun chooseHdr(format: HdrSetting, choice: HdrChoice) {
        _state.update { state ->
            val hdr = if (choice == HdrChoice.Auto) state.hdr - format else state.hdr + (format to choice)
            state.copy(hdr = hdr, hdrPick = null)
        }
        viewModelScope.launch { settings.setHdr(format, choice) }
    }

    override fun closeHdrPick() = _state.update { it.copy(hdrPick = null) }

    override fun back() = leave()

    private suspend fun loadLibraries(): Boolean {
        val libraries = (home.libraries() as? Outcome.Success)?.value ?: return false
        _state.update { it.copy(libraries = libraries) }
        return true
    }

    /** "Who's watching?" of the account's server; Back from there goes to the server choice. */
    private fun whoIsWatching() {
        val server = account?.server ?: return replace(listOf(Screen.Servers))
        replace(listOf(Screen.Servers, Screen.Users(server)))
    }
}
