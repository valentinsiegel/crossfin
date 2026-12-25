package dev.naison.crossfin

import android.app.Application
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.data.jellyfin.jellyfinRepositories
import dev.naison.crossfin.ui.UiGraph
import dev.naison.crossfin.ui.androidUiGraph
import dev.naison.crossfin.ui.licences.parseLicences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** The app's process: it makes what the activity and the screensaver share. */
class CrossfinApp : Application() {
    /**
     * Test switch of debug builds: the player outputs no sound, for testing on a TV someone lives
     * with. Set by the activity, which only does so when the app is debuggable; it stays until the
     * process ends.
     */
    var silentPlayback = false

    /**
     * Made at the first use, on the main thread. One per process: DataStore allows a single
     * instance per file. The only place that names the dispatchers and creates a scope: the rest of
     * the app gets them from here, through the dependency graphs.
     */
    val ui: UiGraph by lazy {
        val coroutines =
            AppCoroutines(
                CoroutineScope(SupervisorJob() + Dispatchers.Main),
                Dispatchers.IO,
                Dispatchers.Default,
            )
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        androidUiGraph(
            this,
            jellyfinRepositories(this, version, coroutines),
            // Only the release build updates itself.
            if (BuildConfig.DEBUG) null else AndroidUpdater(this, coroutines),
            version,
            ::licences,
            coroutines,
            silent = { silentPlayback },
        )
    }

    /** The open-source licences, written by the build (task licencesJson). */
    private fun licences() =
        parseLicences(assets.open("licences.json").bufferedReader().use { it.readText() })
}
