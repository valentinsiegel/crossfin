package dev.naison.crossfin.data.jellyfin

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.Repositories
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import org.jellyfin.sdk.Jellyfin

/**
 * The `:core` repositories backed by a Jellyfin server, one instance of each. Create one per app.
 */
@DependencyGraph(AppScope::class)
internal interface JellyfinData : Repositories {
    val connection: Connection

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides jellyfin: Jellyfin,
            @Provides store: DataStore<Preferences>,
            @Provides @Named("deviceName") deviceName: String,
            @Provides coroutines: AppCoroutines,
        ): JellyfinData
    }
}

internal fun JellyfinData(
    jellyfin: Jellyfin,
    store: DataStore<Preferences>,
    deviceName: String,
    coroutines: AppCoroutines,
): JellyfinData =
    createGraphFactory<JellyfinData.Factory>().create(jellyfin, store, deviceName, coroutines)
