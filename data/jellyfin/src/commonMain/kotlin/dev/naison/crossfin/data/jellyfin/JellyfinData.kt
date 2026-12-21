package dev.naison.crossfin.data.jellyfin

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.LibraryRepository
import dev.naison.crossfin.core.PlaybackRepository
import dev.naison.crossfin.core.ScreensaverRepository
import dev.naison.crossfin.core.SearchRepository
import dev.naison.crossfin.core.SettingsRepository
import org.jellyfin.sdk.Jellyfin

/** The `:core` repositories backed by a Jellyfin server. Create one per app. */
class JellyfinData internal constructor(jellyfin: Jellyfin, store: DataStore<Preferences>, deviceName: String) {
    internal val connection = Connection(jellyfin, AccountStore(store), deviceName)

    val accounts: AccountRepository = JellyfinAccounts(jellyfin, connection)
    val home: HomeRepository = JellyfinHome(connection)
    val library: LibraryRepository = JellyfinLibrary(connection)
    val details: DetailsRepository = JellyfinDetails(connection)
    val search: SearchRepository = JellyfinSearch(connection)
    val images: ImageUrls = JellyfinImages(connection)
    val settings: SettingsRepository = DeviceSettings(store)
    val playback: PlaybackRepository = JellyfinPlayback(connection, settings)
    val screensaver: ScreensaverRepository = JellyfinScreensaver(connection)
}
