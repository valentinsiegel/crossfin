package dev.naison.crossfin.ui

import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.Repositories
import dev.naison.crossfin.core.Updater
import dev.naison.crossfin.ui.film.FilmViewModel
import dev.naison.crossfin.ui.home.HomeViewModel
import dev.naison.crossfin.ui.library.LibraryViewModel
import dev.naison.crossfin.ui.licences.LicencesReader
import dev.naison.crossfin.ui.licences.LicencesViewModel
import dev.naison.crossfin.ui.person.PersonViewModel
import dev.naison.crossfin.ui.player.PlayerEngine
import dev.naison.crossfin.ui.player.PlayerStops
import dev.naison.crossfin.ui.player.PlayerViewModel
import dev.naison.crossfin.ui.screensaver.ScreensaverModel
import dev.naison.crossfin.ui.screensaver.SystemScreensaverModel
import dev.naison.crossfin.ui.search.SearchViewModel
import dev.naison.crossfin.ui.settings.ImageCache
import dev.naison.crossfin.ui.settings.SettingsViewModel
import dev.naison.crossfin.ui.show.ShowViewModel
import dev.naison.crossfin.ui.signin.AddressViewModel
import dev.naison.crossfin.ui.signin.PasswordViewModel
import dev.naison.crossfin.ui.signin.QuickConnectViewModel
import dev.naison.crossfin.ui.signin.ServersViewModel
import dev.naison.crossfin.ui.signin.UsersViewModel
import dev.naison.crossfin.ui.start.StartViewModel
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Includes
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory

/**
 * What the screens are made of, one for the app: the platform's entry point makes it and gives it
 * to [App]. It makes the view models of the screens, a new one at each call: call it in `viewModel
 * { }`, which keeps them.
 */
@DependencyGraph(AppScope::class)
abstract class UiGraph {
    internal abstract val updater: Updater?
    internal abstract val engines: PlayerEngine.Factory
    internal abstract val knownSettings: KnownSettings
    internal abstract val serverChanges: ServerChanges
    internal abstract val screensaver: ScreensaverModel
    internal abstract val systemScreensaver: SystemScreensaverModel
    internal abstract val playerStops: PlayerStops
    internal abstract val start: StartViewModel.Factory
    internal abstract val servers: ServersViewModel
    internal abstract val address: AddressViewModel.Factory
    internal abstract val users: UsersViewModel.Factory
    internal abstract val password: PasswordViewModel.Factory
    internal abstract val quickConnect: QuickConnectViewModel.Factory
    internal abstract val home: HomeViewModel.Factory
    internal abstract val settings: SettingsViewModel.Factory
    internal abstract val licences: LicencesViewModel
    internal abstract val search: SearchViewModel.Factory
    internal abstract val library: LibraryViewModel.Factory
    internal abstract val show: ShowViewModel.Factory
    internal abstract val film: FilmViewModel.Factory
    internal abstract val person: PersonViewModel.Factory
    internal abstract val player: PlayerViewModel.Factory

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Includes repositories: Repositories,
            @Provides updater: Updater?,
            @Provides @Named("version") version: String,
            @Provides licences: LicencesReader,
            @Provides engines: PlayerEngine.Factory,
            @Provides imageCache: ImageCache,
            @Provides coroutines: AppCoroutines,
        ): UiGraph
    }
}

/** The [UiGraph] of the app, with what the platform gives. */
internal fun UiGraph(
    repositories: Repositories,
    updater: Updater?,
    version: String,
    licences: LicencesReader,
    engines: PlayerEngine.Factory,
    imageCache: ImageCache,
    coroutines: AppCoroutines,
): UiGraph =
    createGraphFactory<UiGraph.Factory>()
        .create(repositories, updater, version, licences, engines, imageCache, coroutines)
