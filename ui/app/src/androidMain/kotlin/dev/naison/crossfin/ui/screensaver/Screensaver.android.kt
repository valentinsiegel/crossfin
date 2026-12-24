package dev.naison.crossfin.ui.screensaver

import android.hardware.display.DisplayManager
import android.view.Display
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize

// Through DisplayManager: a DreamService is not a visual context, whose own display cannot be read.
@Composable
internal actual fun screenMode(): IntSize? {
    val context = LocalContext.current
    return remember(context) {
        val mode =
            context
                .getSystemService(DisplayManager::class.java)
                ?.getDisplay(Display.DEFAULT_DISPLAY)
                ?.mode
        mode?.let { IntSize(it.physicalWidth, it.physicalHeight) }
    }
}
