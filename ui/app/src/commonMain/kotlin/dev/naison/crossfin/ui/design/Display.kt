package dev.naison.crossfin.ui.design

import androidx.compose.runtime.staticCompositionLocalOf
import dev.naison.crossfin.core.ClockSetting
import dev.naison.crossfin.core.DisplaySettings

/**
 * Settings › Display › On screen as the screens follow them: the clocks, the badges of the cards
 * and the detail screens' backdrop. The app gives the stored values; until they are read, the
 * defaults.
 */
val LocalDisplay = staticCompositionLocalOf { DisplaySettings() }

/** The clock of the top bar: "While browsing" or "Always" (HandNew). */
val ClockSetting.whileBrowsing: Boolean
    get() = this == ClockSetting.WhileBrowsing || this == ClockSetting.Always

/** The clock of the player: "During playback" or "Always" (board PlClock). */
val ClockSetting.duringPlayback: Boolean
    get() = this == ClockSetting.DuringPlayback || this == ClockSetting.Always
