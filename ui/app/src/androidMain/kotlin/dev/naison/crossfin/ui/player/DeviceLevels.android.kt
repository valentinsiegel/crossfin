package dev.naison.crossfin.ui.player

import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.math.roundToInt

@Composable
internal actual fun rememberDeviceLevels(): DeviceLevels {
    val context = LocalContext.current
    val levels = remember(context) { AndroidLevels(context) }
    DisposableEffect(levels) { onDispose { levels.restore() } }
    return levels
}

/**
 * The brightness of the activity's window, which overrides the system's while it is set, and the
 * volume of the media stream.
 */
private class AndroidLevels(private val context: Context) : DeviceLevels {
    private val window = context.activity()?.window
    private val audio = context.getSystemService(AudioManager::class.java)
    private val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)

    override var brightness: Float
        // Before the first swipe the window follows the system's setting.
        get() = window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: systemBrightness()
        set(value) = setWindow(value.coerceIn(MIN_BRIGHTNESS, 1f))

    override var volume: Float
        get() = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
        set(value) =
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (value * maxVolume).roundToInt(), 0)

    fun restore() = setWindow(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)

    private fun setWindow(brightness: Float) {
        val window = window ?: return
        window.attributes = window.attributes.apply { screenBrightness = brightness }
    }

    /** The system's setting, 0 to 255 (android.provider.Settings.System.SCREEN_BRIGHTNESS). */
    private fun systemBrightness() =
        (Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) /
                255f)
            .coerceIn(MIN_BRIGHTNESS, 1f)
}

/** Not 0: some screens turn off at 0. */
private const val MIN_BRIGHTNESS = 0.01f
