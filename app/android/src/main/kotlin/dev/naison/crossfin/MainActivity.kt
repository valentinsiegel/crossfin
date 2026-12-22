package dev.naison.crossfin

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.naison.crossfin.data.jellyfin.JellyfinData
import dev.naison.crossfin.ui.App
import dev.naison.crossfin.ui.licences.parseLicences
import dev.naison.crossfin.ui.player.preloadCapabilities
import dev.naison.crossfin.ui.player.silentPlayback
import dev.naison.crossfin.ui.settings.useImageCacheSize

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge to edge: the window then reports the keyboard's insets, which the address field needs.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        preloadCapabilities(applicationContext)
        // Test switch, debug builds only: "am start ... --ez silent true" plays without sound until the process ends.
        val debuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (debuggable && intent.getBooleanExtra("silent", false)) silentPlayback = true
        val jellyfin = jellyfinData()
        // Only the release build updates itself.
        val updater = if (debuggable) null else AndroidUpdater(applicationContext)
        setContent {
            with(jellyfin) { App(accounts, home, details, images, search, library, playback, settings, screensaver, updater, appVersion(), ::licences, onExit = ::finish) }
        }
    }
}

/** One per process, shared by the activity and the screensaver: DataStore allows a single instance per file. */
private var data: JellyfinData? = null

/** The process's [JellyfinData]. Main thread only. */
internal fun Context.jellyfinData(): JellyfinData = data ?: JellyfinData(applicationContext, appVersion()).also {
    data = it
    useImageCacheSize(it.settings)
}

/** The open-source licences, written by the build (task licencesJson). */
private fun Context.licences() = parseLicences(assets.open("licences.json").bufferedReader().use { it.readText() })

private fun Context.appVersion(): String = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
