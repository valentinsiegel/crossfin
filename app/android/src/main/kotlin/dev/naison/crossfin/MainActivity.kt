package dev.naison.crossfin

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.naison.crossfin.core.Repositories
import dev.naison.crossfin.data.jellyfin.jellyfinRepositories
import dev.naison.crossfin.ui.App
import dev.naison.crossfin.ui.licences.parseLicences
import dev.naison.crossfin.ui.player.preloadCapabilities
import dev.naison.crossfin.ui.player.silentPlayback
import dev.naison.crossfin.ui.settings.useImageCacheSize

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge to edge: the window then reports the keyboard's insets, which the address field
        // needs.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        preloadCapabilities(applicationContext)
        // Test switch, debug builds only: "am start ... --ez silent true" plays without sound until
        // the process ends.
        val debuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (debuggable && intent.getBooleanExtra("silent", false)) silentPlayback = true
        val repositories = repositories()
        // Only the release build updates itself.
        val updater = if (debuggable) null else AndroidUpdater(applicationContext)
        setContent {
            App(repositories, updater, appVersion(), ::licences, onExit = ::finish)
        }
    }
}

/**
 * One per process, shared by the activity and the screensaver: DataStore allows a single instance
 * per file.
 */
private var repositories: Repositories? = null

/** The process's [Repositories]. Main thread only. */
internal fun Context.repositories(): Repositories =
    repositories
        ?: jellyfinRepositories(applicationContext, appVersion()).also {
            repositories = it
            useImageCacheSize(it.settings)
        }

/** The open-source licences, written by the build (task licencesJson). */
private fun Context.licences() =
    parseLicences(assets.open("licences.json").bufferedReader().use { it.readText() })

private fun Context.appVersion(): String =
    packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
