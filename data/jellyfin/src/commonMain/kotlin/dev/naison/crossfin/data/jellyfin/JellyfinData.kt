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
import io.ktor.client.engine.HttpClientEngine

/**
 * The `:core` repositories backed by a Jellyfin server, one instance of each. Create one per app.
 */
@DependencyGraph(AppScope::class)
internal interface JellyfinData : Repositories {
    val connection: Connection

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides engine: HttpClientEngine,
            @Provides search: ServerSearch,
            @Provides store: DataStore<Preferences>,
            @Provides @Named("appVersion") appVersion: String,
            @Provides @Named("deviceName") deviceName: String,
            @Provides coroutines: AppCoroutines,
        ): JellyfinData
    }
}

/**
 * [engine] makes the HTTP requests and [search] looks for servers on the local network: both are
 * the platform's.
 */
internal fun JellyfinData(
    engine: HttpClientEngine,
    search: ServerSearch,
    store: DataStore<Preferences>,
    appVersion: String,
    deviceName: String,
    coroutines: AppCoroutines,
): JellyfinData =
    createGraphFactory<JellyfinData.Factory>()
        .create(engine, search, store, appVersion, deviceName, coroutines)
