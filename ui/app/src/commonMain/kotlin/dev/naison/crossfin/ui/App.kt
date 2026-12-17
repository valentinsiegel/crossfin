package dev.naison.crossfin.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.LibraryRepository
import dev.naison.crossfin.core.SearchRepository
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.ProvideTextStyles
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.home.HomeScreen
import dev.naison.crossfin.ui.home.HomeViewModel
import dev.naison.crossfin.ui.film.FilmScreen
import dev.naison.crossfin.ui.film.FilmViewModel
import dev.naison.crossfin.ui.library.LibraryScreen
import dev.naison.crossfin.ui.library.LibraryViewModel
import dev.naison.crossfin.ui.person.PersonScreen
import dev.naison.crossfin.ui.person.PersonViewModel
import dev.naison.crossfin.ui.search.SearchScreen
import dev.naison.crossfin.ui.search.SearchViewModel
import dev.naison.crossfin.ui.settings.SettingsScreen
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

/**
 * Root of the common UI. Every target calls it from its entry point. [onExit] leaves the app (Back
 * on the first screen is left to the platform). Screens change with a cut: no transition.
 */
@Composable
fun App(
    accounts: AccountRepository,
    home: HomeRepository,
    details: DetailsRepository,
    images: ImageUrls,
    search: SearchRepository,
    library: LibraryRepository,
    onExit: () -> Unit,
) {
    // Held by a view model of the activity, so that it survives a recreation (TV language change)
    // together with the screens' view models, whose navigation acts on it.
    val backStack = viewModel { BackStack() }.screens
    val push: (Screen) -> Unit = { backStack.add(it) }
    val back: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) else onExit() }
    val replace: (List<Screen>) -> Unit = { screens ->
        backStack.addAll(screens)
        backStack.removeRange(0, backStack.size - screens.size)
    }
    ProvideTextStyles { Screens(Repositories(accounts, home, details, images, search, library), backStack, push, back, replace, onExit) }
}

@Composable
private fun Screens(
    repositories: Repositories,
    backStack: List<Screen>,
    push: (Screen) -> Unit,
    back: () -> Unit,
    replace: (List<Screen>) -> Unit,
    onExit: () -> Unit,
) {
    val accounts = repositories.accounts
    val signedIn = { replace(listOf(Screen.Home)) }
    NavDisplay(
        backStack = backStack,
        modifier = Modifier.fillMaxSize().background(Colors.Background),
        onBack = back,
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        transitionSpec = { CUT },
        popTransitionSpec = { CUT },
        predictivePopTransitionSpec = { CUT },
        entryProvider = { key ->
            NavEntry(key) {
                when (key) {
                    Screen.Start -> {
                        val vm = viewModel { StartViewModel(accounts, replace) }
                        val unreachable by vm.unreachable.collectAsState()
                        if (unreachable) ServerError(vm::restore, onExit) else StartScreen()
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
                            UsersViewModel(accounts, key.server, signedIn) { push(Screen.Password(key.server, it.name, expired = true)) }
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
                            with(repositories) { HomeViewModel(home, details, accounts, images, push, replace, onExit) }
                        }
                        val state by vm.state.collectAsState()
                        LifecycleStartEffect(vm) {
                            vm.onShown()
                            onStopOrDispose { vm.onHidden() }
                        }
                        HomeScreen(state, vm)
                    }
                    Screen.Settings -> {
                        val vm = viewModel { SettingsViewModel(accounts, replace) }
                        val state by vm.state.collectAsState()
                        SettingsScreen(state, vm, back)
                    }
                    Screen.Search -> {
                        val vm = viewModel { with(repositories) { SearchViewModel(search, accounts, images, push, replace) } }
                        val state by vm.state.collectAsState()
                        SearchScreen(state, vm, back)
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
                            with(repositories) { ShowViewModel(details, accounts, images, key.showId, key.episode, push, replace, back) }
                        }
                        val state by vm.state.collectAsState()
                        LifecycleStartEffect(vm) {
                            vm.onShown()
                            onStopOrDispose { vm.onHidden() }
                        }
                        ShowScreen(state, vm)
                    }
                    is Screen.Film -> {
                        val vm = viewModel { with(repositories) { FilmViewModel(details, accounts, images, key.filmId, push, replace, back) } }
                        val state by vm.state.collectAsState()
                        LifecycleStartEffect(vm) {
                            vm.onShown()
                            onStopOrDispose { vm.onHidden() }
                        }
                        FilmScreen(state, vm)
                    }
                    is Screen.Person -> {
                        val vm = viewModel { with(repositories) { PersonViewModel(details, accounts, images, key.personId, push, replace, back) } }
                        val state by vm.state.collectAsState()
                        PersonScreen(state, vm)
                    }
                    is Screen.Player -> TemporaryScreen()
                }
            }
        },
    )
}

/** No transition between screens: motion is not designed yet. */
private val CUT = ContentTransform(EnterTransition.None, ExitTransition.None, sizeTransform = null)

private class Repositories(
    val accounts: AccountRepository,
    val home: HomeRepository,
    val details: DetailsRepository,
    val images: ImageUrls,
    val search: SearchRepository,
    val library: LibraryRepository,
)

/** The app's back stack. */
private class BackStack : ViewModel() {
    val screens = mutableStateListOf<Screen>(Screen.Start)
}
