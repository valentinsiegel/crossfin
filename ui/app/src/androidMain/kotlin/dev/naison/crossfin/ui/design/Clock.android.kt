package dev.naison.crossfin.ui.design

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.time.LocalTime

@Composable
internal actual fun systemUses24Hour(): Boolean = DateFormat.is24HourFormat(LocalContext.current)

internal actual fun localMillisOfDay(): Long = LocalTime.now().toNanoOfDay() / 1_000_000
