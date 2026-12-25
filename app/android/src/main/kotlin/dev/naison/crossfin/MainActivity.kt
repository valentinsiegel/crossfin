package dev.naison.crossfin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.naison.crossfin.ui.App

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge to edge: the window then reports the keyboard's insets, which the address field
        // needs.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as CrossfinApp
        // Test switch: "am start ... --ez silent true" plays without sound until the process ends.
        // BuildConfig.DEBUG is a constant: the release build does not hold this code.
        if (BuildConfig.DEBUG && intent.getBooleanExtra("silent", false)) app.silentPlayback = true
        val graph = app.ui
        setContent { App(graph, onExit = ::finish) }
    }
}
