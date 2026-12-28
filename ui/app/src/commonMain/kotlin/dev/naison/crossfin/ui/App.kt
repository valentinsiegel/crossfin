package dev.naison.crossfin.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.DisplaySettings
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.ui.design.AnNav
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.FocusRingArea
import dev.naison.crossfin.ui.design.LocalDisplay
import dev.naison.crossfin.ui.design.LocalKeys
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.LocalScreenShown
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.ProvideMotion
import dev.naison.crossfin.ui.design.ProvideTextStyles
import dev.naison.crossfin.ui.design.ProvideTouch
import dev.naison.crossfin.ui.design.ScreenShown
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.ToastHost
import dev.naison.crossfin.ui.design.ToastState
import dev.naison.crossfin.ui.design.WindowHost
import dev.naison.crossfin.ui.design.ease
import dev.naison.crossfin.ui.design.mainDelay
import dev.naison.crossfin.ui.film.FilmScreen
import dev.naison.crossfin.ui.home.HomeScreen
import dev.naison.crossfin.ui.library.LibraryScreen
import dev.naison.crossfin.ui.licences.LicenceScreen
import dev.naison.crossfin.ui.licences.LicencesScreen
import dev.naison.crossfin.ui.person.PersonScreen
import dev.naison.crossfin.ui.player.PlayerExit
import dev.naison.crossfin.ui.player.PlayerScreen
import dev.naison.crossfin.ui.player.PlayerToast
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.toast_cant_play_episode
import dev.naison.crossfin.ui.resources.toast_cant_play_film
import dev.naison.crossfin.ui.resources.toast_cant_switch_user
import dev.naison.crossfin.ui.resources.toast_connection_lost
import dev.naison.crossfin.ui.resources.toast_playback_not_started
import dev.naison.crossfin.ui.resources.toast_playback_stopped
import dev.naison.crossfin.ui.resources.toast_server_no_answer
import dev.naison.crossfin.ui.screensaver.Screensaver
import dev.naison.crossfin.ui.screensaver.ScreensaverHost
import dev.naison.crossfin.ui.search.SearchScreen
import dev.naison.crossfin.ui.settings.SettingsScreen
import dev.naison.crossfin.ui.show.ShowScreen
import dev.naison.crossfin.ui.signin.AddressScreen
import dev.naison.crossfin.ui.signin.PasswordScreen
import dev.naison.crossfin.ui.signin.QuickConnectScreen
import dev.naison.crossfin.ui.signin.ServersScreen
import dev.naison.crossfin.ui.signin.SwitchUserWindow
import dev.naison.crossfin.ui.signin.UserTile
import dev.naison.crossfin.ui.signin.UsersScreen
import dev.naison.crossfin.ui.signin.UsersUiState
import dev.naison.crossfin.ui.start.StartScreen
import dev.naison.crossfin.ui.update.Updates
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import org.jetbrains.compose.resources.stringResource

/**
 * Root of the common UI. Every target calls it from its entry point, with the app's [graph].
 * [onExit] leaves the app (Back on the first screen is left to the platform, except on the start
 * screen). Screens change with the screen change animation of the level in force (AnNavMin,
 * AnNavNorm). The screensaver starts when someone is signed in, nothing plays and no key was
 * pressed for "Start after" (Settings › Screensaver) with the app in front; a key closes it and
 * goes no further. [touch]: the device is a phone or a tablet, used by touch (see [ProvideTouch]).
 */
@Composable
fun App(graph: UiGraph, touch: Boolean = false, onExit: () -> Unit) {
    // Held by a view model of the activity, so that it survives a recreation (TV language change)
    // together with the screens' view models, whose navigation acts on it.
    val stack = viewModel { BackStack() }
    val backStack = stack.screens
    SideEffect { stack.exit = onExit }
    val exit: () -> Unit = { stack.exit() }
    val updates = graph.updater?.let { viewModel { Updates(it) } }
    if (updates != null) {
        // Resumed, not started: the TV's settings can open as a side panel, which only pauses the
        // app.
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { updates.onForeground() }
        // An install ends the app: not while a player waits for the user's return.
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
            if (backStack.none { it is Screen.Player }) updates.onBackground()
        }
    }
    val known = viewModel { graph.knownSettings }
    val animations by known.animations.collectAsState()
    val display by known.display.collectAsState()
    val push: (Screen) -> Unit = stack::open
    val back: () -> Unit = {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) else exit()
    }
    val replace: (List<Screen>) -> Unit = { screens ->
        backStack.addAll(screens)
        backStack.removeRange(0, backStack.size - screens.size)
    }
    ProvideTouch(touch) {
        ProvideTextStyles {
            ProvideMotion(animations ?: Animations.Normal) {
                CompositionLocalProvider(LocalDisplay provides (display ?: DisplaySettings())) {
                    Screens(graph, known, updates, stack, push, back, replace, exit)
                }
            }
        }
    }
}

@Composable
private fun Screens(
    graph: UiGraph,
    known: KnownSettings,
    updates: Updates?,
    stack: BackStack,
    push: (Screen) -> Unit,
    back: () -> Unit,
    replace: (List<Screen>) -> Unit,
    onExit: () -> Unit,
) {
    val backStack = stack.screens
    val phone = LocalPhone.current
    SideEffect { stack.phone = phone }
    val signedIn: (Account) -> Unit = { replace(listOf(Screen.Home(it))) }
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
                    replace(
                        backStack.dropLast(2) +
                            show.copy(known = below.known, logoKnown = below.logoKnown),
                    )
                // The next episode was not played: its show detail opens over the screen playback
                // started from.
                show != null && exit.following -> replace(backStack.dropLast(1) + show)
                else -> back()
            }
        }
    }
    // Back was pressed on the start screen: Home, if it comes next, opens with "Leave the app?"
    // (ExitAsk).
    val backOnStart = remember { booleanArrayOf(false) }
    val motion = LocalMotion.current
    val saverSettings by known.screensaver.collectAsState()
    val signed by known.account.collectAsState()
    // Only the app in front counts the time without keys: behind another app or Android's
    // screensaver, the screensaver closes and the count starts again on return.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val inFront = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val changes = viewModel { graph.serverChanges }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(changes, owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) { changes.follow() }
    }
    val keys = LocalKeys.current
    val playing = remember { mutableStateOf(false) }
    var saverShown by remember { mutableStateOf(false) }
    // A flow, not a state: a key press does not compose the app again.
    val pressed = remember { MutableStateFlow(0) }
    val saver = saverSettings
    val touch = LocalTouch.current
    // The user button of Home and the line "User" of Settings: a window by touch (SwTbL2), "Who's
    // watching?" over the screen on the TV (SwB1).
    val switchUser: () -> Unit = {
        val server = known.account.value?.server
        if (touch) stack.switchingUser = true else if (server != null) push(Screen.Users(server))
    }
    LaunchedEffect(
        saverShown,
        saver?.inApp,
        saver?.startAfter,
        playing.value,
        signed,
        inFront,
    ) {
        if (!inFront) saverShown = false
        if (
            saver == null ||
                // A phone or a tablet has no screensaver (tablet rules).
                touch ||
                !saver.inApp ||
                signed == null ||
                playing.value ||
                !inFront ||
                saverShown
        )
            return@LaunchedEffect
        // Each key starts the wait again.
        pressed.collectLatest {
            mainDelay(saver.startAfter.inWholeMilliseconds)
            saverShown = true
        }
    }
    Box(
        Modifier.fillMaxSize().onPreviewKeyEvent { event ->
            if (!saverShown) {
                pressed.update { it + 1 }
                return@onPreviewKeyEvent false
            }
            // The release of the key that closes it goes nowhere either.
            if (event.type == KeyEventType.KeyDown) {
                keys.swallowRelease(event.key)
                saverShown = false
            }
            true
        },
    ) {
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.fillMaxSize().background(Colors.Background),
            onBack = back,
            entryDecorators =
                listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                    OPAQUE,
                ),
            transitionSpec = {
                screenChange(motion, back = false, islandStays = islandStays())
            },
            popTransitionSpec = { screenChange(motion, back = true, islandStays = islandStays()) },
            predictivePopTransitionSpec = { screenChange(motion, back = true) },
            entryProvider = { key ->
                val island = phone && (key is Screen.Home || key.besideHome)
                NavEntry(key, metadata = if (island) mapOf(ISLAND to true) else emptyMap()) {
                    // The screen that leaves stays drawn during the screen change: it lets the
                    // focus go.
                    ScreenShown(backStack.lastOrNull() == key) {
                        when (key) {
                            Screen.Start -> {
                                val vm = viewModel {
                                    graph.start.create(
                                        { screens ->
                                            if (screens.singleOrNull() !is Screen.Home)
                                                backOnStart[0] = false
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
                                    // Back before Home is there does not quit: Home opens with
                                    // "Leave the app?".
                                    NavigationBackHandler(
                                        rememberNavigationEventState(NavigationEventInfo.None),
                                        isBackEnabled = LocalScreenShown.current,
                                        onBackCompleted = { backOnStart[0] = true },
                                    )
                                    StartScreen()
                                }
                            }
                            Screen.Servers -> {
                                val vm = viewModel { graph.servers }
                                val state by vm.state.collectAsState()
                                ServersScreen(
                                    state,
                                    { push(Screen.Users(it)) },
                                    { push(Screen.Address) },
                                    vm::search,
                                )
                            }
                            Screen.Address -> {
                                val vm = viewModel {
                                    graph.address.create { push(Screen.Users(it)) }
                                }
                                val state by vm.state.collectAsState()
                                AddressScreen(
                                    state,
                                    vm::onAddressChange,
                                    vm::check,
                                    vm::connect,
                                    vm::cancel,
                                    back,
                                )
                            }
                            is Screen.Users -> {
                                val vm = viewModel {
                                    graph.users.create(
                                        key.server,
                                        signedIn,
                                        onPassword = { push(Screen.Password(key.server, it.name)) },
                                    ) {
                                        push(Screen.Password(key.server, it.name, expired = true))
                                    }
                                }
                                val state by vm.state.collectAsState()
                                UsersScreen(
                                    key.server.name,
                                    state,
                                    onUser = { tile ->
                                        if (tile.current) back()
                                        else
                                            tile.saved?.let(vm::open)
                                                ?: push(
                                                    Screen.Password(key.server, tile.user.name),
                                                )
                                    },
                                    onAnotherAccount = { push(Screen.Password(key.server, null)) },
                                    onRetry = vm::load,
                                    onBack = back,
                                )
                            }
                            is Screen.Password -> {
                                val vm = viewModel {
                                    graph.password.create(
                                        key.server,
                                        key.userName,
                                        key.expired,
                                        signedIn,
                                    )
                                }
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
                                val vm = viewModel {
                                    graph.quickConnect.create(key.server, signedIn)
                                }
                                val state by vm.state.collectAsState()
                                LifecycleStartEffect(vm) {
                                    vm.resume()
                                    onStopOrDispose { vm.pause() }
                                }
                                QuickConnectScreen(state, vm::start, back)
                            }
                            is Screen.Home -> {
                                val vm = viewModel {
                                    graph.home.create(
                                        push,
                                        replace,
                                        onExit,
                                        switchUser,
                                        updates,
                                        known.home.value,
                                    )
                                }
                                val state by vm.state.collectAsState()
                                // Under the screensaver or the "Switch user" window its carousel
                                // stops.
                                val covered = saverShown || stack.switchingUser
                                LifecycleStartEffect(vm, covered) {
                                    if (!covered) vm.onShown()
                                    onStopOrDispose { vm.onHidden() }
                                }
                                OnServerChange(changes, vm::refresh)
                                val askExit = remember { backOnStart[0] }
                                LaunchedEffect(vm) {
                                    backOnStart[0] = false
                                    if (askExit) vm.back()
                                }
                                HomeScreen(state, vm)
                            }
                            Screen.Settings -> {
                                val vm = viewModel {
                                    graph.settings.create(replace, back, updates, push, switchUser)
                                }
                                val state by vm.state.collectAsState()
                                SettingsScreen(state, vm)
                            }
                            Screen.Licences -> {
                                val vm = viewModel { graph.licences }
                                val projects by vm.projects.collectAsState()
                                LicencesScreen(projects, { push(Screen.Licence(it)) }, back)
                            }
                            is Screen.Licence -> LicenceScreen(key.project, back)
                            is Screen.Search -> {
                                val vm = viewModel {
                                    graph.search.create(key.libraries, push, replace, back)
                                }
                                val state by vm.state.collectAsState()
                                OnServerChange(changes, vm::refresh)
                                SearchScreen(state, vm)
                            }
                            is Screen.Library -> {
                                val vm = viewModel {
                                    graph.library.create(
                                        key.libraryId,
                                        key.libraries,
                                        push,
                                        replace,
                                        back,
                                    )
                                }
                                val state by vm.state.collectAsState()
                                OnServerChange(changes, vm::refresh)
                                LibraryScreen(state, vm)
                            }
                            is Screen.Show -> {
                                val vm = viewModel {
                                    graph.show.create(
                                        key.showId,
                                        key.episodeId,
                                        key.seasonId,
                                        key.seasonNumber,
                                        key.known,
                                        key.logoKnown,
                                        push,
                                        replace,
                                        back,
                                    )
                                }
                                val state by vm.state.collectAsState()
                                LifecycleEventEffect(Lifecycle.Event.ON_START) { vm.onShown() }
                                OnServerChange(changes, vm::refresh)
                                ShowScreen(state, vm)
                            }
                            is Screen.Film -> {
                                val vm = viewModel {
                                    graph.film.create(
                                        key.filmId,
                                        key.known,
                                        key.overview,
                                        key.knownAt,
                                        push,
                                        replace,
                                        back,
                                    )
                                }
                                val state by vm.state.collectAsState()
                                LifecycleEventEffect(Lifecycle.Event.ON_START) { vm.onShown() }
                                OnServerChange(changes, vm::refresh)
                                FilmScreen(state, vm)
                            }
                            is Screen.Person -> {
                                val vm = viewModel {
                                    graph.person.create(
                                        key.personId,
                                        key.name,
                                        key.image,
                                        push,
                                        replace,
                                        back,
                                    )
                                }
                                val state by vm.state.collectAsState()
                                OnServerChange(changes, vm::refresh)
                                PersonScreen(state, vm)
                            }
                            is Screen.Player -> {
                                val vm = viewModel {
                                    graph.player.create(
                                        graph.engines.create(),
                                        key.itemId,
                                        key.start,
                                        key.opening,
                                        replace,
                                    ) {
                                        closePlayer(key, it)
                                    }
                                }
                                val state by vm.state.collectAsState()
                                val position = vm.position.collectAsState()
                                val skipFill = vm.skipFill.collectAsState()
                                val upNextFill = vm.upNextFill.collectAsState()
                                DisposableEffect(state.playing) {
                                    playing.value = state.playing
                                    onDispose { playing.value = false }
                                }
                                LifecycleStartEffect(vm) {
                                    vm.onForeground()
                                    onStopOrDispose { vm.onBackground() }
                                }
                                PlayerScreen(
                                    state,
                                    vm,
                                    position = { position.value },
                                    skipFill = { skipFill.value },
                                    upNextFill = { upNextFill.value },
                                    video = { vm.engine.Video(state.playing, state.fit) },
                                    subtitles = { bottom ->
                                        vm.engine.Subtitles(bottom, state.subtitleLook)
                                    },
                                )
                            }
                        }
                    }
                }
            },
        )
        SwitchUser(graph, stack, signed, push, signedIn, playerToasts)
        ToastHost(playerToasts)
        ScreensaverHost(saverShown) { Screensaver { graph.screensaver } }
    }
}

/**
 * The "Switch user" window over Home or Settings, on a phone or a tablet, while
 * [BackStack.switchingUser]. It closes before another screen opens. When the server does not
 * answer, it closes with a toast in [toasts] and the user stays the same.
 */
@Composable
private fun SwitchUser(
    graph: UiGraph,
    stack: BackStack,
    account: Account?,
    push: (Screen) -> Unit,
    signedIn: (Account) -> Unit,
    toasts: ToastState,
) {
    val close = { stack.switchingUser = false }
    val failed =
        ToastData(
            stringResource(Res.string.toast_cant_switch_user),
            stringResource(Res.string.toast_server_no_answer),
        )
    WindowHost(account?.server.takeIf { stack.switchingUser }, close) { server ->
        val open: (Screen) -> Unit = {
            close()
            push(it)
        }
        // A view model for each opening: the list and the user signed in are read again.
        CompositionLocalProvider(
            LocalViewModelStoreOwner provides rememberViewModelStoreOwner(),
        ) {
            val vm = viewModel {
                graph.users.create(
                    server,
                    onSignedIn = {
                        close()
                        signedIn(it)
                    },
                    onPassword = { open(Screen.Password(server, it.name)) },
                    onExpired = { open(Screen.Password(server, it.name, expired = true)) },
                )
            }
            val state by vm.state.collectAsState()
            // The last list stays while the window closes.
            var users by remember { mutableStateOf(emptyList<UserTile>()) }
            LaunchedEffect(state) {
                when (val now = state) {
                    is UsersUiState.Loaded -> users = now.users
                    UsersUiState.Loading -> Unit
                    UsersUiState.Unreachable -> {
                        close()
                        toasts.show(failed)
                    }
                }
            }
            SwitchUserWindow(
                server.name,
                users,
                onUser = { tile ->
                    if (tile.current) close()
                    else tile.saved?.let(vm::open) ?: open(Screen.Password(server, tile.user.name))
                },
                onAnotherAccount = { open(Screen.Password(server, null)) },
            )
        }
    }
}

@Composable
private fun playerToastTexts(): Map<PlayerToast, ToastData> {
    val notStarted = stringResource(Res.string.toast_playback_not_started)
    return mapOf(
        PlayerToast.CantPlayEpisode to
            ToastData(stringResource(Res.string.toast_cant_play_episode), notStarted),
        PlayerToast.CantPlayFilm to
            ToastData(stringResource(Res.string.toast_cant_play_film), notStarted),
        PlayerToast.Stopped to
            ToastData(
                stringResource(Res.string.toast_playback_stopped),
                stringResource(Res.string.toast_connection_lost),
            ),
    )
}

/**
 * The screen change of [motion] (AnNavMin, AnNavNorm), opening a screen or going [back]. The screen
 * on top is the new one when opening and the one left on Back. [islandStays]: between two screens
 * with the island of a phone, always the crossfade: the island, at the same place in both, stays.
 */
internal fun screenChange(
    motion: Motion,
    back: Boolean,
    islandStays: Boolean = false,
): ContentTransform =
    when (if (islandStays && motion == Motion.Normal) Motion.Minimal else motion) {
        Motion.None -> CUT
        // Crossfade: the screen on top fades over the other, which stays as it is
        // (ExitTransition.None keeps it drawn while the transition lasts).
        Motion.Minimal ->
            if (back) {
                ContentTransform(
                    EnterTransition.None,
                    fadeOut(ease(AnNav.MINIMAL)),
                    sizeTransform = null,
                )
            } else {
                ContentTransform(
                    fadeIn(ease(AnNav.MINIMAL)),
                    ExitTransition.None,
                    sizeTransform = null,
                )
            }
        Motion.Normal ->
            if (back) {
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
 * No transition between screens. The screen that leaves is hidden at once: with ExitTransition.None
 * it stays drawn, over or under the new one, for the frames the transition lasts.
 */
private val CUT = ContentTransform(EnterTransition.None, fadeOut(snap()), sizeTransform = null)

/**
 * Screens are opaque: while two are drawn, the one below never shows through the other. Each has
 * its own focus ring, which never glides from one screen to the next.
 */
private val OPAQUE =
    NavEntryDecorator<Screen>(
        decorate = { entry ->
            FocusRingArea {
                Box(Modifier.fillMaxSize().background(Colors.Background)) { entry.Content() }
            }
        },
    )

/**
 * Settings › Display, Home screen, Screensaver and the animations as last read, null until then,
 * and the [account] signed in. The start screen moves on once the first three are read ([read]): no
 * screen shows the defaults before the stored values.
 */
@Inject
internal class KnownSettings(settings: SettingsRepository, accounts: AccountRepository) :
    ViewModel() {
    val display = settings.display.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val home = settings.home.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val animations = settings.animations.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val screensaver = settings.screensaver.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val account = accounts.currentAccount

    suspend fun read() {
        display.filterNotNull().first()
        home.filterNotNull().first()
        animations.filterNotNull().first()
    }
}

/** The screens that have the island on a phone, beside Home: one at a time over Home. */
private val Screen.besideHome
    get() = this is Screen.Library || this is Screen.Search

/** Marks the entries of the screens with the island of a phone, for the change between them. */
private const val ISLAND = "island"

/** True when both screens of the change have the island of a phone. */
private fun AnimatedContentTransitionScope<Scene<Screen>>.islandStays() =
    listOf(initialState, targetState).all { ISLAND in it.entries.last().metadata }

/**
 * The app's back stack, and [exit], which leaves the app through the activity that shows it now:
 * the screens' view models outlive the activity that created them (TV language change).
 * [switchingUser]: the "Switch user" window is open (touch). [phone]: a screen opened from the
 * island takes the place of the one shown, so that Back returns to Home.
 */
internal class BackStack : ViewModel() {
    val screens = mutableStateListOf<Screen>(Screen.Start)
    var exit: () -> Unit = {}
    var switchingUser by mutableStateOf(false)
    var phone = false

    fun open(screen: Screen) {
        val top = screens.last()
        if (phone && screen.besideHome && top.besideHome) screens[screens.lastIndex] = screen
        else screens.add(screen)
    }
}
