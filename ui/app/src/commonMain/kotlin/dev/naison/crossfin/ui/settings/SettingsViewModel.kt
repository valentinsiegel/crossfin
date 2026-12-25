package dev.naison.crossfin.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.AdvancedSettings
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.AudioSettings
import dev.naison.crossfin.core.DisplaySettings
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.HomeRow
import dev.naison.crossfin.core.HomeSettings
import dev.naison.crossfin.core.LanguageSettings
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Passthrough
import dev.naison.crossfin.core.PlaybackSettings
import dev.naison.crossfin.core.ScreensaverRepository
import dev.naison.crossfin.core.ScreensaverSettings
import dev.naison.crossfin.core.SegmentKind
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.core.SignInSettings
import dev.naison.crossfin.core.SubtitleSettings
import dev.naison.crossfin.core.homeRows
import dev.naison.crossfin.core.logFailure
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.update.UpdateState
import dev.naison.crossfin.ui.update.Updates
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.Named
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The categories of Settings, in their order (SetNav). */
enum class SettingsPage {
    Playback,
    Subtitles,
    Audio,
    Home,
    Display,
    Advanced,
    Account,
    About,
}

/**
 * The choices windows of the settings (HandSettings: OK on a setting with choices opens its
 * window), "Rows and their order" (SetRows1) and "Clear image cache?" (SetAdvClear).
 */
sealed interface SettingWindow {
    /** The windows of each category: its function draws them all. */
    sealed interface Playback : SettingWindow

    sealed interface SubtitlesAudio : SettingWindow

    sealed interface Home : SettingWindow

    sealed interface Display : SettingWindow

    sealed interface Advanced : SettingWindow

    data object StillWatching : Playback

    data class Segment(val kind: SegmentKind) : Playback

    data object SkipButtonTime : Playback

    data object VideoQuality : Playback

    data object PictureFit : Playback

    data object JumpLength : Playback

    data object ResumeEarlier : Playback

    data object SubtitleLanguage : SubtitlesAudio

    data object TextSize : SubtitlesAudio

    data object TextColour : SubtitlesAudio

    data object Background : SubtitlesAudio

    data object Position : SubtitlesAudio

    data object AudioLanguage : SubtitlesAudio

    data object SoundOutput : SubtitlesAudio

    data object Rows : Home

    data object KeepInContinueWatching : Home

    data object Clock : Display

    data object TimeFormat : Display

    data object AutoSignIn : SettingWindow

    data object H264Level : Advanced

    data object HevcLevel : Advanced

    data class PassthroughChoice(val format: Passthrough) : Advanced

    data object ImageCacheSize : Advanced

    data object ClearImageCache : Advanced
}

/**
 * The windows of Settings › Screensaver: "Start after" (SetSaverStart), "Libraries"
 * (SetDisplayLibs), "Age rating" (SetSaverAge).
 */
enum class SaverWindow {
    StartAfter,
    Libraries,
    Age,
}

/**
 * [page]: the category shown on the right. [pickAnimations]: the "Animations" window (board
 * SetAnimPick). [askSignOut]: the "Sign out?" window (board SetSignOutAsk). [signOutFailed]: the
 * toast "Can't sign out". [saver]: Settings › Screensaver; [libraries] and [ages] are the server's,
 * null and empty until they arrive; [saverWindow]: its window open. Settings › About: [version]
 * installed, [serverVersion] null until it arrives, [update] null in builds that do not update
 * themselves, [whatsNew]: the "What's new" window (board SetAboutNew). Settings › Advanced: [hdr],
 * the HDR formats not on Auto; [hdrWindow], the "HDR formats" window (board SetAdvHdr); [hdrPick],
 * the format whose choices are open over it (board SetAdvHdrPick). The other settings: [playback],
 * [subtitles], [audio], [home], [display], [signIn], [advanced] as kept on this device;
 * [languages], the server's, null until they arrive; [accounts], the accounts saved on this TV;
 * [imageCacheUsed], in bytes, null until known; [window], the window open over them.
 */
data class SettingsUiState(
    val userName: String,
    val serverName: String,
    val page: SettingsPage = SettingsPage.Playback,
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
    val playback: PlaybackSettings = PlaybackSettings(),
    val subtitles: SubtitleSettings = SubtitleSettings(),
    val audio: AudioSettings = AudioSettings(),
    val languages: LanguageSettings? = null,
    val home: HomeSettings = HomeSettings(),
    val display: DisplaySettings = DisplaySettings(),
    val signIn: SignInSettings = SignInSettings(),
    val accounts: List<Account> = emptyList(),
    val advanced: AdvancedSettings = AdvancedSettings(),
    val imageCacheUsed: Long? = null,
    val window: SettingWindow? = null,
) {
    /**
     * The rows of "Rows and their order": the ones Home has with the libraries known, in the user's
     * order. Null until the libraries arrive.
     */
    val homeRows: List<HomeRow>?
        get() = libraries?.let { home.homeRows(homeRowIds(it)) }
}

/**
 * The rows Home has, in its own order: "Continue watching", then "Recently added" of each library.
 */
internal fun homeRowIds(libraries: List<Library>) =
    listOf(HomeRow.CONTINUE_WATCHING) + libraries.map { HomeRow.recentlyAdded(it.id) }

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

    fun openLicences() {}

    fun openHdr() {}

    fun closeHdr() {}

    fun pickHdr(format: HdrSetting) {}

    fun chooseHdr(format: HdrSetting, choice: HdrChoice) {}

    fun closeHdrPick() {}

    fun openWindow(window: SettingWindow) {}

    fun closeWindow() {}

    fun changePlayback(change: (PlaybackSettings) -> PlaybackSettings) {}

    fun changeSubtitles(change: (SubtitleSettings) -> SubtitleSettings) {}

    fun changeAudio(change: (AudioSettings) -> AudioSettings) {}

    fun changeLanguages(change: (LanguageSettings) -> LanguageSettings) {}

    fun changeHome(change: (HomeSettings) -> HomeSettings) {}

    fun changeDisplay(change: (DisplaySettings) -> DisplaySettings) {}

    fun changeSignIn(change: (SignInSettings) -> SignInSettings) {}

    fun changeAdvanced(change: (AdvancedSettings) -> AdvancedSettings) {}

    /** "Rows and their order": moves the row [by] places, -1 up, 1 down. */
    fun moveRow(id: String, by: Int) {}

    fun toggleRow(id: String) {}

    fun clearImageCache() {}

    fun back() {}
}

/**
 * Settings (boards SetNav to SetAdvClear, HandSettings). A choice applies at once and is kept on
 * this device, but the language settings, kept on the server. The page shows at once; the server's
 * languages and libraries, the saved accounts and the [imageCache] used fill in when they arrive.
 * Screensaver (boards SetSaverStart, SetDisplayLibs, SetSaverAge): a library is turned on or off in
 * its window, the last one used stays on. Account (boards SetAccount, SetSignOutAsk, HandNew2):
 * "Switch user" and "Sign out" open "Who's watching?" on the same server, through [replace]; after
 * "Switch user" the account stays saved on this TV. About shows the installed [version] and
 * [updates] (boards SetAbout…), and opens the licences through [push].
 */
@AssistedInject
class SettingsViewModel(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val home: HomeRepository,
    private val screensaver: ScreensaverRepository,
    private val imageCache: ImageCache,
    @Named("version") version: String,
    @Assisted private val replace: (List<Screen>) -> Unit,
    @Assisted private val leave: () -> Unit,
    @Assisted private val updates: Updates?,
    @Assisted private val push: (Screen) -> Unit,
) : ViewModel(), SettingsActions {
    @AssistedFactory
    fun interface Factory {
        fun create(
            replace: (List<Screen>) -> Unit,
            leave: () -> Unit,
            updates: Updates?,
            push: (Screen) -> Unit,
        ): SettingsViewModel
    }

    private val account = accounts.currentAccount.value
    private val _state =
        MutableStateFlow(
            SettingsUiState(
                account?.user?.name.orEmpty(),
                account?.server?.name.orEmpty(),
                version = version,
            ),
        )
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()
    private var signingOut: Job? = null

    init {
        follow(settings.animations) { copy(animations = it) }
        follow(settings.screensaver) { copy(saver = it) }
        follow(settings.hdr) { copy(hdr = it) }
        follow(settings.playback) { copy(playback = it) }
        follow(settings.subtitles) { copy(subtitles = it) }
        follow(settings.audio) { copy(audio = it) }
        follow(settings.home) { copy(home = it) }
        follow(settings.display) { copy(display = it) }
        follow(settings.signIn) { copy(signIn = it) }
        follow(settings.advanced) { copy(advanced = it) }
        follow(accounts.savedAccounts) { copy(accounts = it) }
        viewModelScope.launch { loadLanguages() }
        viewModelScope.launch { readImageCache() }
        viewModelScope.launch { loadLibraries() }
        viewModelScope.launch {
            when (val ages = screensaver.ages()) {
                is Outcome.Success -> _state.update { it.copy(ages = ages.value) }
                // "Age rating" then offers the age chosen and "No limit" only.
                is Outcome.Failure -> Unit
            }
        }
        viewModelScope.launch {
            when (val version = accounts.serverVersion()) {
                is Outcome.Success -> _state.update { it.copy(serverVersion = version.value) }
                // "Server version" stays empty.
                is Outcome.Failure -> Unit
            }
        }
        if (updates != null) follow(updates.state) { copy(update = it) }
    }

    override fun showPage(page: SettingsPage) = _state.update { it.copy(page = page) }

    override fun pickAnimations() = _state.update { it.copy(pickAnimations = true) }

    override fun chooseAnimations(animations: Animations) {
        _state.update { it.copy(animations = animations, pickAnimations = false) }
        viewModelScope.launch { settings.setAnimations(animations).logFailure("saving a setting") }
    }

    override fun closeAnimations() = _state.update { it.copy(pickAnimations = false) }

    override fun changeScreensaver(change: (ScreensaverSettings) -> ScreensaverSettings) =
        changeGroup({ it.saver }, { copy(saver = it) }, change, settings::setScreensaver)

    // The libraries are needed to show the window: asked again if they had not arrived.
    override fun openSaverWindow(window: SaverWindow) {
        if (window != SaverWindow.Libraries || _state.value.libraries != null)
            return _state.update { it.copy(saverWindow = window) }
        viewModelScope.launch {
            if (loadLibraries()) _state.update { it.copy(saverWindow = window) }
        }
    }

    override fun closeSaverWindow() = _state.update { it.copy(saverWindow = null) }

    override fun toggleLibrary(id: String) = changeScreensaver { saver ->
        val excluded = saver.excludedLibraries.let { if (id in it) it - id else it + id }
        if (_state.value.libraries.orEmpty().none { it.id !in excluded }) saver
        else saver.copy(excludedLibraries = excluded)
    }

    override fun switchUser() = whoIsWatching()

    override fun signOut() = _state.update { it.copy(askSignOut = true) }

    override fun cancelSignOut() = _state.update { it.copy(askSignOut = false) }

    override fun confirmSignOut() {
        if (signingOut?.isActive == true) return
        signingOut = viewModelScope.launch {
            when (accounts.signOut()) {
                is Outcome.Success -> whoIsWatching()
                is Outcome.Failure ->
                    _state.update { it.copy(askSignOut = false, signOutFailed = true) }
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

    override fun openLicences() = push(Screen.Licences)

    override fun openHdr() = _state.update { it.copy(hdrWindow = true) }

    override fun closeHdr() = _state.update { it.copy(hdrWindow = false, hdrPick = null) }

    override fun pickHdr(format: HdrSetting) = _state.update { it.copy(hdrPick = format) }

    // OK on a choice applies it and closes the top window only (HandKeys, "Window over a window").
    override fun chooseHdr(format: HdrSetting, choice: HdrChoice) {
        _state.update { state ->
            val hdr =
                if (choice == HdrChoice.Auto) state.hdr - format else state.hdr + (format to choice)
            state.copy(hdr = hdr, hdrPick = null)
        }
        viewModelScope.launch { settings.setHdr(format, choice).logFailure("saving a setting") }
    }

    override fun closeHdrPick() = _state.update { it.copy(hdrPick = null) }

    // A window that needs what the server or the disk gives waits for it: the libraries, the
    // languages, the space used.
    override fun openWindow(window: SettingWindow) {
        val state = _state.value
        when {
            window == SettingWindow.Rows && state.libraries == null ->
                viewModelScope.launch {
                    if (loadLibraries()) _state.update { it.copy(window = window) }
                }
            window.isLanguage() && state.languages == null ->
                viewModelScope.launch {
                    if (loadLanguages()) _state.update { it.copy(window = window) }
                }
            window == SettingWindow.ClearImageCache && state.imageCacheUsed == null -> Unit
            else -> _state.update { it.copy(window = window) }
        }
    }

    override fun closeWindow() = _state.update { it.copy(window = null) }

    override fun changePlayback(change: (PlaybackSettings) -> PlaybackSettings) =
        changeGroup({ it.playback }, { copy(playback = it) }, change, settings::setPlayback)

    override fun changeSubtitles(change: (SubtitleSettings) -> SubtitleSettings) =
        changeGroup({ it.subtitles }, { copy(subtitles = it) }, change, settings::setSubtitles)

    override fun changeAudio(change: (AudioSettings) -> AudioSettings) =
        changeGroup({ it.audio }, { copy(audio = it) }, change, settings::setAudio)

    override fun changeHome(change: (HomeSettings) -> HomeSettings) =
        changeGroup({ it.home }, { copy(home = it) }, change, settings::setHome)

    override fun changeDisplay(change: (DisplaySettings) -> DisplaySettings) =
        changeGroup({ it.display }, { copy(display = it) }, change, settings::setDisplay)

    override fun changeSignIn(change: (SignInSettings) -> SignInSettings) =
        changeGroup({ it.signIn }, { copy(signIn = it) }, change, settings::setSignIn)

    override fun changeAdvanced(change: (AdvancedSettings) -> AdvancedSettings) =
        changeGroup({ it.advanced }, { copy(advanced = it) }, change, settings::setAdvanced)

    // Kept on the server: shown at once; if the server does not take it, the setting goes back to
    // what it was. Not known yet: read first.
    override fun changeLanguages(change: (LanguageSettings) -> LanguageSettings) {
        val before = _state.value.languages
        if (before == null) {
            viewModelScope.launch { if (loadLanguages()) changeLanguages(change) }
            return
        }
        val changed = change(before)
        _state.update { it.copy(languages = changed) }
        viewModelScope.launch {
            if (accounts.setLanguages(changed) is Outcome.Failure)
                _state.update { if (it.languages == changed) it.copy(languages = before) else it }
        }
    }

    // The whole order is kept, so that a library added later comes at the end.
    override fun moveRow(id: String, by: Int) = changeRows { rows ->
        val from = rows.indexOfFirst { it.id == id }
        val to = from + by
        if (from < 0 || to !in rows.indices) rows
        else rows.toMutableList().apply { add(to, removeAt(from)) }
    }

    override fun toggleRow(id: String) = changeRows { rows ->
        rows.map { if (it.id == id) it.copy(shown = !it.shown) else it }
    }

    override fun clearImageCache() {
        _state.update { it.copy(window = null) }
        viewModelScope.launch {
            imageCache.clear()
            readImageCache()
        }
    }

    override fun back() = leave()

    private fun changeRows(change: (List<HomeRow>) -> List<HomeRow>) {
        val rows = _state.value.homeRows ?: return
        changeHome { it.copy(rows = change(rows)) }
    }

    /** Shows [change] of a group of settings at once, and saves it with [save]. */
    private fun <T> changeGroup(
        read: (SettingsUiState) -> T,
        write: SettingsUiState.(T) -> SettingsUiState,
        change: (T) -> T,
        save: suspend (T) -> Outcome<Unit>,
    ) {
        val changed = change(read(_state.value))
        _state.update { it.write(changed) }
        viewModelScope.launch { save(changed).logFailure("saving a setting") }
    }

    private fun <T> follow(flow: Flow<T>, write: SettingsUiState.(T) -> SettingsUiState) {
        viewModelScope.launch { flow.collect { value -> _state.update { it.write(value) } } }
    }

    private suspend fun loadLanguages(): Boolean =
        when (val languages = accounts.languages()) {
            is Outcome.Success -> {
                _state.update { it.copy(languages = it.languages ?: languages.value) }
                true
            }
            is Outcome.Failure -> false
        }

    private suspend fun readImageCache() {
        val used = imageCache.used()
        _state.update { it.copy(imageCacheUsed = used) }
    }

    private fun SettingWindow.isLanguage() =
        this == SettingWindow.SubtitleLanguage || this == SettingWindow.AudioLanguage

    private suspend fun loadLibraries(): Boolean =
        when (val libraries = home.libraries()) {
            is Outcome.Success -> {
                _state.update { it.copy(libraries = libraries.value) }
                true
            }
            is Outcome.Failure -> false
        }

    /** "Who's watching?" of the account's server; Back from there goes to the server choice. */
    private fun whoIsWatching() {
        val server = account?.server ?: return replace(listOf(Screen.Servers))
        replace(listOf(Screen.Servers, Screen.Users(server)))
    }
}
