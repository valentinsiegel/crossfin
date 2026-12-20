package dev.naison.crossfin

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.naison.crossfin.data.jellyfin.JellyfinData
import dev.naison.crossfin.ui.App
import dev.naison.crossfin.ui.player.preloadCapabilities
import dev.naison.crossfin.ui.player.silentPlayback

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge to edge: the window then reports the keyboard's insets, which the address field needs.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        preloadCapabilities(applicationContext)
        // Test switch, debug builds only: "am start ... --ez silent true" plays without sound until the process ends.
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 && intent.getBooleanExtra("silent", false)) silentPlayback = true
        val jellyfin = data ?: JellyfinData(applicationContext, appVersion()).also { data = it }
        setContent { App(jellyfin.accounts, jellyfin.home, jellyfin.details, jellyfin.images, jellyfin.search, jellyfin.library, jellyfin.playback, jellyfin.settings, onExit = ::finish) }
    }

    private fun appVersion(): String = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()

    private companion object {
        /** One per process, not per activity: DataStore allows a single instance per file. */
        var data: JellyfinData? = null
    }
}
