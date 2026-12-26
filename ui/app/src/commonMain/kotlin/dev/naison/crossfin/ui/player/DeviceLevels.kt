package dev.naison.crossfin.ui.player

import androidx.compose.runtime.Composable

/**
 * The brightness of the screen while the player shows and the volume of the media, each from 0 to
 * 1: what a vertical swipe on the picture changes on a phone or a tablet (tablet rules).
 */
internal interface DeviceLevels {
    var brightness: Float
    var volume: Float
}

/** The levels of this device. The brightness goes back to the system's when the player closes. */
@Composable internal expect fun rememberDeviceLevels(): DeviceLevels
