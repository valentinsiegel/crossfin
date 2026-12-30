package dev.naison.crossfin.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.outputVolume
import platform.UIKit.UIScreen

@Composable
internal actual fun rememberDeviceLevels(): DeviceLevels {
    val levels = remember { IosLevels() }
    DisposableEffect(levels) { onDispose { levels.restore() } }
    return levels
}

/**
 * The brightness of the screen, which is the system's own: the one of before comes back when the
 * player closes. iOS lets an app read the volume but not set it: a swipe does not change it.
 */
private class IosLevels : DeviceLevels {
    private val screen = UIScreen.mainScreen
    private val before = screen.brightness

    override var brightness: Float
        get() = screen.brightness.toFloat()
        set(value) {
            screen.brightness = value.coerceIn(0f, 1f).toDouble()
        }

    override var volume: Float
        get() = AVAudioSession.sharedInstance().outputVolume
        set(_) {}

    fun restore() {
        screen.brightness = before
    }
}
