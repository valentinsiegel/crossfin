package dev.naison.crossfin

import android.service.dreams.DreamService
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import dev.naison.crossfin.ui.screensaver.SystemScreensaver

/**
 * Android's screensaver: the app's screensaver, with its pictures and settings. Android decides when it
 * starts; any key ends it. A DreamService is no activity: Compose needs the lifecycle and saved state
 * owners an activity would give.
 */
class ScreensaverService : DreamService(), SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this).apply { performAttach() }

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedState.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        val jellyfin = jellyfinData()
        setContentView(
            ComposeView(this).apply {
                setViewTreeLifecycleOwner(this@ScreensaverService)
                setViewTreeSavedStateRegistryOwner(this@ScreensaverService)
                setContent { with(jellyfin) { SystemScreensaver(accounts, home, screensaver, settings, images) } }
            },
        )
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
    }

    override fun onDreamingStopped() {
        super.onDreamingStopped()
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
    }

    override fun onDestroy() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        super.onDestroy()
    }
}
