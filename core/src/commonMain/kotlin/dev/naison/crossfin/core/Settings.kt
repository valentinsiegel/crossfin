package dev.naison.crossfin.core

import kotlinx.coroutines.flow.Flow

/** "Animations" in Settings › Display (HandNew8). */
enum class Animations { Normal, Minimal }

/** The app's settings, kept on this device. */
interface SettingsRepository {
    /** [Animations.Normal] until the user changes it. */
    val animations: Flow<Animations>

    suspend fun setAnimations(animations: Animations)
}
