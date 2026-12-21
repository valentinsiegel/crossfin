package dev.naison.crossfin.core

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.Flow

/** "Animations" in Settings › Display (HandNew8). */
enum class Animations { Normal, Minimal }

/**
 * Settings › Screensaver (boards SetSaverStart, SetSaverAge, HandSettings); the defaults are the values
 * drawn. [inApp] and [startAfter] are for the app's own screensaver only; the rest is for both screensavers.
 * [highResolution]: only backdrops at least as large as the TV's screen mode. [excludedLibraries]: the
 * libraries turned off, so that a library added later is used. [maxAge]: titles up to this age rating;
 * null for no limit.
 */
data class ScreensaverSettings(
    val inApp: Boolean = true,
    val startAfter: Duration = 5.minutes,
    val highResolution: Boolean = true,
    val logo: Boolean = false,
    val moveClock: Boolean = true,
    val excludedLibraries: Set<String> = emptySet(),
    val maxAge: Int? = 12,
)

/** The app's settings, kept on this device. */
interface SettingsRepository {
    /** [Animations.Normal] until the user changes it. */
    val animations: Flow<Animations>

    suspend fun setAnimations(animations: Animations)

    /** [ScreensaverSettings] defaults until the user changes them. */
    val screensaver: Flow<ScreensaverSettings>

    suspend fun setScreensaver(screensaver: ScreensaverSettings)
}
