package dev.naison.crossfin.ui.design

import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import java.time.LocalTime

@Composable
internal actual fun systemUses24Hour(): Boolean =
    tvSetting(Settings.System.getUriFor(Settings.System.TIME_12_24), DateFormat::is24HourFormat)

internal actual fun localMillisOfDay(): Long = LocalTime.now().toNanoOfDay() / 1_000_000
