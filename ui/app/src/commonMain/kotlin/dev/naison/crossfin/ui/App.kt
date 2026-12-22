package dev.naison.crossfin.ui

import coil3.compose.LocalPlatformContext
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.LibraryRepository
import dev.naison.crossfin.core.PlaybackRepository
import dev.naison.crossfin.core.ScreensaverRepository
import dev.naison.crossfin.core.SearchRepository
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.core.Updater
import dev.naison.crossfin.ui.design.AnNav
import dev.naison.crossfin.ui.design.LocalDisplay
import dev.naison.crossfin.core.DisplaySettings
import androidx.compose.runtime.CompositionLocalProvider
import dev.naison.crossfin.ui.design.FocusRingArea
import dev.naison.crossfin.ui.design.Keys
import dev.naison.crossfin.ui.design.mainDelay
import dev.naison.crossfin.ui.screensaver.Screensaver
import dev.naison.crossfin.ui.screensaver.ScreensaverHost
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.ProvideMotion
import dev.naison.crossfin.ui.design.LocalScreenShown
import dev.naison.crossfin.ui.design.ScreenShown
import dev.naison.crossfin.ui.design.ease
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.ProvideTextStyles
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.ToastHost
import dev.naison.crossfin.ui.design.ToastState
import dev.naison.crossfin.ui.player.PlayerExit
import dev.naison.crossfin.ui.player.PlayerScreen
import dev.naison.crossfin.ui.player.PlayerToast
import dev.naison.crossfin.ui.player.PlayerViewModel
import dev.naison.crossfin.ui.player.Subtitles
import dev.naison.crossfin.ui.player.VideoSurface
import dev.naison.crossfin.ui.player.rememberEngineFactory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.toast_cant_play_episode
import dev.naison.crossfin.ui.resources.toast_cant_play_film
import dev.naison.crossfin.ui.resources.toast_connection_lost
import dev.naison.crossfin.ui.resources.toast_playback_not_started
import dev.naison.crossfin.ui.resources.toast_playback_stopped
import org.jetbrains.compose.resources.stringResource
import dev.naison.crossfin.ui.home.HomeScreen
import dev.naison.crossfin.ui.home.HomeViewModel
import dev.naison.crossfin.ui.film.FilmScreen
import dev.naison.crossfin.ui.film.FilmViewModel
import dev.naison.crossfin.ui.library.LibraryScreen
import dev.naison.crossfin.ui.licences.LicenceScreen
import dev.naison.crossfin.ui.licences.LicencesScreen
import dev.naison.crossfin.ui.licences.LicencesViewModel
import dev.naison.crossfin.ui.licences.LicensedProject
import dev.naison.crossfin.ui.library.LibraryViewModel
import dev.naison.crossfin.ui.person.PersonScreen
import dev.naison.crossfin.ui.person.PersonViewModel
import dev.naison.crossfin.ui.search.SearchScreen
import dev.naison.crossfin.ui.search.SearchViewModel
import dev.naison.crossfin.ui.settings.SettingsScreen
import dev.naison.crossfin.ui.settings.CoilImageCache
import dev.naison.crossfin.ui.settings.SettingsViewModel
import dev.naison.crossfin.ui.show.ShowScreen
import dev.naison.crossfin.ui.show.ShowViewModel
import dev.naison.crossfin.ui.signin.AddressScreen
import dev.naison.crossfin.ui.signin.AddressViewModel
import dev.naison.crossfin.ui.signin.PasswordScreen
import dev.naison.crossfin.ui.signin.PasswordViewModel
import dev.naison.crossfin.ui.signin.QuickConnectScreen
import dev.naison.crossfin.ui.signin.QuickConnectViewModel
import dev.naison.crossfin.ui.signin.ServersScreen
import dev.naison.crossfin.ui.signin.ServersViewModel
import dev.naison.crossfin.ui.signin.UsersScreen
import dev.naison.crossfin.ui.signin.UsersViewModel
import dev.naison.crossfin.ui.start.StartScreen
import dev.naison.crossfin.ui.start.StartViewModel
import dev.naison.crossfin.ui.update.Updates

/**
 * Root of the common UI. Every target calls it from its entry point. [onExit] leaves the app (Back
 * on the first screen is left to the platform, except on the start screen). Screens change with the
 * screen change animation of the level in force (AnNavMin, AnNavNorm). The screensaver starts when
 * someone is signed in, nothing plays and no key was pressed for "Start after" (Settings › Screensaver)
 * with the app in front; a key closes it and goes no further. [updater]: the app's updates, null in builds
 * that do not update themselves; [version]: the installed version; [licences]: reads the open-source licences,
 * called off the main thread.
 */
@Composable
fun App(
    accounts: AccountRepository,
    home: HomeRepository,
    details: DetailsRepository,
    images: ImageUrls,
    search: SearchRepository,
    library: LibraryRepository,
    playback: PlaybackRepository,
    settings: SettingsRepository,
    screensaver: ScreensaverRepository,
    updater: Updater? = null,
    version: String = "",
    licences: () -> List<LicensedProject> = { emptyList() },
    onExit: () -> Unit,
) {
    val updates = updater?.let { viewModel { Updates(it) } }
    if (updates != null) {
        // Resumed, not started: the TV's settings can open as a side panel, which only pauses the app.
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { updates.onForeground() }
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) { updates.onBackground() }
    }
    val animations by settings.animations.collectAsState(Animations.Normal)
    val known = viewModel { KnownSettings(settings) }
    val display by known.display.collectAsState()
    // Held by a view model of the activity, so that it survives a recreation (TV language change)
    // together with the screens' view models, whose navigation acts on it.
    val backStack = viewModel { BackStack() }.screens
    val push: (Screen) -> Unit = { backStack.add(it) }
    val back: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) else onExit() }
    val replace: (List<Screen>) -> Unit = { screens ->
        backStack.addAll(screens)
        backStack.removeRange(0, backStack.size - screens.size)
    }
    ProvideTextStyles {
        ProvideMotion(animations) {
            CompositionLocalProvider(LocalDisplay provides (display ?: DisplaySettings())) {
                Screens(Repositories(accounts, home, details, images, search, library, playback, settings, screensaver, updates, version, licences), known, backStack, push, back, replace, onExit)
            }
        }
    }
}

@Composable
private fun Screens(
    repositories: Repositories,
    known: KnownSettings,
    backStack: List<Screen>,
    push: (Screen) -> Unit,
    back: () -> Unit,
    replace: (List<Screen>) -> Unit,
    onExit: () -> Unit,
) {
    val accounts = repositories.accounts
    val signedIn = { replace(listOf(Screen.Home)) }
    val playerToasts = remember { ToastState() }
    val toastTexts = playerToastTexts()
    // Back to the screen playback started from, with the toast of a failure (HandBehave); the show
    // detail below opens on the episode played last (NavBack).
    val closePlayer: (Screen.Player, PlayerExit) -> Unit = { key, exit ->
        if (backStack.lastOrNull() == key) {
            exit.toast?.let { playerToasts.show(toastTexts.getValue(it)) }
            val below = backStack.getOrNull(backStack.size - 2)
            val show = exit.show
            when {
                // The detail below is replaced: what its opener knew goes on to its replacement.
                show != null && below is Screen.Show && below.showId == show.showId ->
                    replace(backStack.dropLast(2) + show.copy(known = below.known, logoKnown = below.logoKnown))
                // The next episode was not played: its show detail opens over the screen playback started from.
                show != null && exit.following -> replace(backStack.dropLast(1) + show)
                else -> back()
            }
        }
    }
    // Back was pressed on the start screen: Home, if it comes next, opens with "Leave the app?" (ExitAsk).
    val backOnStart = remember { booleanArrayOf(false) }
    val motion = LocalMotion.current
    val saverSettings by repositories.settings.screensaver.collectAsState(null)
    val signed by accounts.currentAccount.collectAsState()
    // Only the app in front counts the time without keys: behind another app or Android's screensaver, the
    // screensaver closes and the count starts again on return.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val inFront = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val playing = remember { mutableStateOf(false) }
    var saverShown by remember { mutableStateOf(false) }
    var keys by remember { mutableIntStateOf(0) }
    val saver = saverSettings
    LaunchedEffect(keys, saverShown, saver?.inApp, saver?.startAfter, playing.value, signed, inFront) {
        if (!inFront) saverShown = false
        if (saver == null || !saver.inApp || signed == null || playing.value || !inFront || saverShown) return@LaunchedEffect
        mainDelay(saver.startAfter.inWholeMilliseconds)
        saverShown = true
    }
    Box(
        Modifier.fillMaxSize().onPreviewKeyEvent { event ->
            if (!saverShown) {
                keys++
                return@onPreviewKeyEvent false
            }
            // The release of the key that closes it goes nowhere either.
            if (event.type == KeyEventType.KeyDown) {
                Keys.swallowRelease(event.key)
                saverShown = false
            }
            true
        },
    ) {
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.fillMaxSize().background(Colors.Background),
            onBack = back,
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator(), OPAQUE),
            transitionSpec = { screenChange(motion, back = false) },
            popTransitionSpec = { screenChange(motion, back = true) },
            predictivePopTransitionSpec = { screenChange(motion, back = true) },
            entryProvider = { key ->
                NavEntry(key) {
                    // The screen that leaves stays drawn during the screen change: it lets the focus go.
                    ScreenShown(backStack.lastOrNull() == key) {
                        when (key) {
                            Screen.Start -> {
                                val vm = viewModel {
                                    StartViewModel(
                                        accounts,
                                        repositories.settings,
                                        { screens ->
                                            if (screens != listOf(Screen.Home)) backOnStart[0] = false
                                            replace(screens)
                                        },
                                        known::read,
                                    )
                                }
                                val unreachable by vm.unreachable.collectAsState()
                                if (unreachable) {
                                    SideEffect { backOnStart[0] = false }
                                    ServerError(vm::restore, onExit)
                                } else {
                                    // Back before Home is there does not quit: Home opens with "Leave the app?".
                                    NavigationBackHandler(
                                        rememberNavigationEventState(NavigationEventInfo.None),
                                        isBackEnabled = LocalScreenShown.current,
                                        onBackCompleted = { backOnStart[0] = true },
                                    )
                                    StartScreen()
                                }
                            }
                            Screen.Servers -> {
                                val vm = viewModel { ServersViewModel(accounts) }
                                val state by vm.state.collectAsState()
                                ServersScreen(state, { push(Screen.Users(it)) }, { push(Screen.Address) }, vm::search)
                            }
                            Screen.Address -> {
                                val vm = viewModel { AddressViewModel(accounts) { push(Screen.Users(it)) } }
                                val state by vm.state.collectAsState()
                                AddressScreen(state, vm::onAddressChange, vm::check, vm::connect, vm::cancel, back)
                            }
                            is Screen.Users -> {
                                val vm = viewModel {
                                    UsersViewModel(
                                        accounts,
                                        repositories.settings,
                                        key.server,
                                        signedIn,
                                        onPassword = { push(Screen.Password(key.server, it.name)) },
                                    ) { push(Screen.Password(key.server, it.name, expired = true)) }
                                }
                                val state by vm.state.collectAsState()
                                UsersScreen(
                                    key.server.name,
                                    state,
                                    onUser = { tile -> tile.saved?.let(vm::open) ?: push(Screen.Password(key.server, tile.user.name)) },
                                    onAnotherAccount = { push(Screen.Password(key.server, null)) },
                                    onRetry = vm::load,
                                    onBack = back,
                                )
                            }
                            is Screen.Password -> {
                                val vm = viewModel { PasswordViewModel(accounts, key.server, key.userName, key.expired, signedIn) }
                                val state by vm.state.collectAsState()
                                PasswordScreen(
                                    state,
                                    vm::onUserNameChange,
                                    vm::onPasswordChange,
                                    vm::onPasswordShownChange,
                                    vm::signIn,
                                    vm::cancel,
                                    onQuickConnect = { push(Screen.QuickConnect(key.server)) },
                                    onBack = back,
                                )
                            }
                            is Screen.QuickConnect -> {
                                val vm = viewModel { QuickConnectViewModel(accounts, key.server, signedIn) }
                                val state by vm.state.collectAsState()
                                LifecycleStartEffect(vm) {
                                    vm.resume()
                                    onStopOrDispose { vm.pause() }
                                }
                                QuickConnectScreen(state, vm::start, back)
                            }
                            Screen.Home -> {
                                val vm = viewModel {
                                    with(repositories) { HomeViewModel(home, details, accounts, images, settings, push, replace, onExit, updates = updates, known = known.home.value) }
                                }
                                val state by vm.state.collectAsState()
                                LifecycleStartEffect(vm) {
                                    vm.onShown()
                                    onStopOrDispose { vm.onHidden() }
                                }
                                val askExit = remember { backOnStart[0] }
                                LaunchedEffect(vm) {
                                    backOnStart[0] = false
                                    if (askExit) vm.back()
                                }
                                HomeScreen(state, vm)
                            }
                            Screen.Settings -> {
                                val context = LocalPlatformContext.current
                                val vm = viewModel {
                                    with(repositories) { SettingsViewModel(accounts, settings, home, screensaver, replace, back, updates, version, CoilImageCache(context), push) }
                                }
                                val state by vm.state.collectAsState()
                                SettingsScreen(state, vm)
                            }
                            Screen.Licences -> {
                                val vm = viewModel { LicencesViewModel(repositories.licences) }
                                val projects by vm.projects.collectAsState()
                                LicencesScreen(projects, { push(Screen.Licence(it)) }, back)
                            }
                            is Screen.Licence -> LicenceScreen(key.project, back)
                            Screen.Search -> {
                                val vm = viewModel { with(repositories) { SearchViewModel(search, accounts, images, push, replace, back) } }
                                val state by vm.state.collectAsState()
                                SearchScreen(state, vm)
                            }
                            is Screen.Library -> {
                                val vm = viewModel {
                                    with(repositories) { LibraryViewModel(library, accounts, images, key.libraryId, key.libraries, push, replace, back) }
                                }
                                val state by vm.state.collectAsState()
                                LibraryScreen(state, vm)
                            }
                            is Screen.Show -> {
                                val vm = viewModel {
                                    with(repositories) { ShowViewModel(details, accounts, images, key.showId, key.episodeId, key.seasonId, key.seasonNumber, key.known, key.logoKnown, push, replace, back) }
                                }
                                val state by vm.state.collectAsState()
                                LifecycleEventEffect(Lifecycle.Event.ON_START) { vm.onShown() }
                                ShowScreen(state, vm)
                            }
                            is Screen.Film -> {
                                val vm = viewModel { with(repositories) { FilmViewModel(details, accounts, images, key.filmId, key.known, key.overview, key.knownAt, push, replace, back) } }
                                val state by vm.state.collectAsState()
                                LifecycleEventEffect(Lifecycle.Event.ON_START) { vm.onShown() }
                                FilmScreen(state, vm)
                            }
                            is Screen.Person -> {
                                val vm = viewModel { with(repositories) { PersonViewModel(details, accounts, images, key.personId, key.name, key.image, push, replace, back) } }
                                val state by vm.state.collectAsState()
                                PersonScreen(state, vm)
                            }
                            is Screen.Player -> {
                                val newEngine = rememberEngineFactory()
                                val vm = viewModel {
                                    with(repositories) {
                                        PlayerViewModel(playback, accounts, settings, images, newEngine(), key.itemId, key.start, key.opening, replace) { closePlayer(key, it) }
                                    }
                                }
                                val state by vm.state.collectAsState()
                                val position = vm.position.collectAsState()
                                DisposableEffect(state.playing) {
                                    playing.value = state.playing
                                    onDispose { playing.value = false }
                                }
                                LifecycleStartEffect(vm) { onStopOrDispose { vm.onBackground() } }
                                PlayerScreen(
                                    state,
                                    vm,
                                    position = { position.value },
                                    video = { VideoSurface(vm.engine, keepScreenOn = state.playing, fit = state.fit) },
                                    subtitles = { bottom -> Subtitles(vm.engine, bottom, state.subtitleLook) },
                                )
                            }
                        }
                    }
                }
            },
        )
        ToastHost(playerToasts)
        ScreensaverHost(saverShown) { with(repositories) { Screensaver(home, screensaver, settings, images) } }
    }
}

@Composable
private fun playerToastTexts(): Map<PlayerToast, ToastData> {
    val notStarted = stringResource(Res.string.toast_playback_not_started)
    return mapOf(
        PlayerToast.CantPlayEpisode to ToastData(stringResource(Res.string.toast_cant_play_episode), notStarted),
        PlayerToast.CantPlayFilm to ToastData(stringResource(Res.string.toast_cant_play_film), notStarted),
        PlayerToast.Stopped to ToastData(stringResource(Res.string.toast_playback_stopped), stringResource(Res.string.toast_connection_lost)),
    )
}

/**
 * The screen change of [motion] (AnNavMin, AnNavNorm), opening a screen or going [back]. The screen
 * on top is the new one when opening and the one left on Back.
 */
internal fun screenChange(motion: Motion, back: Boolean): ContentTransform = when (motion) {
    Motion.None -> CUT
    // Crossfade: the screen on top fades over the other, which stays as it is (ExitTransition.None
    // keeps it drawn while the transition lasts).
    Motion.Minimal -> if (back) {
        ContentTransform(EnterTransition.None, fadeOut(ease(AnNav.MINIMAL)), sizeTransform = null)
    } else {
        ContentTransform(fadeIn(ease(AnNav.MINIMAL)), ExitTransition.None, sizeTransform = null)
    }
    Motion.Normal -> if (back) {
        val enter = ease<Float>(AnNav.NORMAL_BACK_IN, AnNav.NORMAL_BACK_IN_DELAY)
        val exit = ease<Float>(AnNav.NORMAL_BACK_OUT)
        ContentTransform(
            fadeIn(enter) + scaleIn(enter, AnNav.NORMAL_BACK_IN_SCALE),
            fadeOut(exit) + scaleOut(exit, AnNav.NORMAL_BACK_OUT_SCALE),
            sizeTransform = null,
        )
    } else {
        val enter = ease<Float>(AnNav.NORMAL_OPEN_IN, AnNav.NORMAL_OPEN_IN_DELAY)
        val exit = ease<Float>(AnNav.NORMAL_OPEN_OUT)
        ContentTransform(
            fadeIn(enter) + scaleIn(enter, AnNav.NORMAL_OPEN_IN_SCALE),
            fadeOut(exit) + scaleOut(exit, AnNav.NORMAL_OPEN_OUT_SCALE),
            sizeTransform = null,
        )
    }
}

/**
 * No transition between screens. The screen that leaves is hidden at once: with ExitTransition.None it
 * stays drawn, over or under the new one, for the frames the transition lasts.
 */
private val CUT = ContentTransform(EnterTransition.None, fadeOut(snap()), sizeTransform = null)

/**
 * Screens are opaque: while two are drawn, the one below never shows through the other. Each has
 * its own focus ring, which never glides from one screen to the next.
 */
private val OPAQUE = NavEntryDecorator<Screen>(decorate = { entry ->
    FocusRingArea { Box(Modifier.fillMaxSize().background(Colors.Background)) { entry.Content() } }
})

private class Repositories(
    val accounts: AccountRepository,
    val home: HomeRepository,
    val details: DetailsRepository,
    val images: ImageUrls,
    val search: SearchRepository,
    val library: LibraryRepository,
    val playback: PlaybackRepository,
    val settings: SettingsRepository,
    val screensaver: ScreensaverRepository,
    val updates: Updates?,
    val version: String,
    val licences: () -> List<LicensedProject>,
)

/**
 * Settings › Display and Home screen as last read, null until then. The start screen moves on once both are read
 * ([read]): no screen shows the defaults before the stored values.
 */
private class KnownSettings(settings: SettingsRepository) : ViewModel() {
    val display = settings.display.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val home = settings.home.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    suspend fun read() {
        display.filterNotNull().first()
        home.filterNotNull().first()
    }
}

/** The app's back stack. */
private class BackStack : ViewModel() {
    val screens = mutableStateListOf<Screen>(Screen.Start)
}
