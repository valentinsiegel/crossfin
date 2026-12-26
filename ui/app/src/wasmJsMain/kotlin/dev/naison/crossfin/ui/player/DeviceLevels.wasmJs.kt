package dev.naison.crossfin.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** A browser gives neither level: a swipe does nothing. */
@Composable internal actual fun rememberDeviceLevels(): DeviceLevels = remember { NoLevels() }

private class NoLevels : DeviceLevels {
    override var brightness: Float
        get() = 1f
        set(_) {}

    override var volume: Float
        get() = 1f
        set(_) {}
}
