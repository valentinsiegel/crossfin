package dev.naison.crossfin.ui

import dev.naison.crossfin.core.Repositories
import dev.naison.crossfin.ui.film.FilmViewModel
import dev.naison.crossfin.ui.home.HomeViewModel
import dev.naison.crossfin.ui.library.LibraryViewModel
import dev.naison.crossfin.ui.licences.LicencesReader
import dev.naison.crossfin.ui.licences.LicencesViewModel
import dev.naison.crossfin.ui.person.PersonViewModel
import dev.naison.crossfin.ui.player.PlayerViewModel
import dev.naison.crossfin.ui.search.SearchViewModel
import dev.naison.crossfin.ui.settings.SettingsViewModel
import dev.naison.crossfin.ui.show.ShowViewModel
import dev.naison.crossfin.ui.signin.AddressViewModel
import dev.naison.crossfin.ui.signin.PasswordViewModel
import dev.naison.crossfin.ui.signin.QuickConnectViewModel
import dev.naison.crossfin.ui.signin.ServersViewModel
import dev.naison.crossfin.ui.signin.UsersViewModel
import dev.naison.crossfin.ui.start.StartViewModel
import dev.naison.crossfin.ui.update.Updates
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Includes
import dev.zacsweers.metro.Provides

/**
 * Makes the view models of the screens, a new one at each call: call it in `viewModel { }`, which
 * keeps them.
 */
@DependencyGraph
internal interface UiGraph {
    val knownSettings: KnownSettings
    val serverChanges: ServerChanges
    val start: StartViewModel.Factory
    val servers: ServersViewModel
    val address: AddressViewModel.Factory
    val users: UsersViewModel.Factory
    val password: PasswordViewModel.Factory
    val quickConnect: QuickConnectViewModel.Factory
    val home: HomeViewModel.Factory
    val settings: SettingsViewModel.Factory
    val licences: LicencesViewModel
    val search: SearchViewModel.Factory
    val library: LibraryViewModel.Factory
    val show: ShowViewModel.Factory
    val film: FilmViewModel.Factory
    val person: PersonViewModel.Factory
    val player: PlayerViewModel.Factory

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Includes repositories: Repositories,
            @Provides updates: Updates?,
            @Provides version: String,
            @Provides licences: LicencesReader,
        ): UiGraph
    }
}
