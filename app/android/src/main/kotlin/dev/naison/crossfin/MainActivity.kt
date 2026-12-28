package dev.naison.crossfin

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import dev.naison.crossfin.ui.App
import dev.naison.crossfin.ui.design.PHONE_LIMIT_DP

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge to edge: the window then reports the keyboard's insets, which the address field
        // needs.
        // The app is always dark: light icons in the system bars, whatever the system's theme.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        super.onCreate(savedInstanceState)
        holdPhoneUpright()
        val app = application as CrossfinApp
        // Test switch: "am start ... --ez silent true" plays without sound until the process ends.
        // BuildConfig.DEBUG is a constant: the release build does not hold this code.
        if (BuildConfig.DEBUG && intent.getBooleanExtra("silent", false)) app.silentPlayback = true
        // Android 17 and later ask the user before an app reaches the home network, where most
        // servers are. The app starts after the answer: its first screen already looks for them.
        // When the answer is no, it starts too: a server may be on the internet.
        if (savedInstanceState == null && !reachesLocalNetwork())
            localNetwork.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        else show()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The player holds the screen in landscape itself.
        if (requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
            holdPhoneUpright()
    }

    /** A phone shows the app in portrait only, but the player; a tablet, both ways. */
    private fun holdPhoneUpright() {
        val phone =
            (application as CrossfinApp).touch &&
                resources.configuration.smallestScreenWidthDp < PHONE_LIMIT_DP
        requestedOrientation =
            if (phone) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    private val localNetwork =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { show() }

    private var shown = false

    private fun show() {
        if (shown) return
        shown = true
        val app = application as CrossfinApp
        val graph = app.ui
        setContent { App(graph, app.touch, onExit = ::finish) }
    }

    private fun reachesLocalNetwork() =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN ||
            checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) ==
                PackageManager.PERMISSION_GRANTED
}
