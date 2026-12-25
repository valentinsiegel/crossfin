package dev.naison.crossfin.ui.design

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import dev.naison.crossfin.core.TimeFormat as CoreTimeFormat
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.clock_am
import dev.naison.crossfin.ui.resources.clock_pm
import org.jetbrains.compose.resources.stringResource

/** Setting "Time format", kept in core with the other settings. */
typealias TimeFormat = CoreTimeFormat

/** Whether the TV's own setting is 24-hour. Follows changes. */
@Composable internal expect fun systemUses24Hour(): Boolean

/** Milliseconds since local midnight, now. */
internal expect fun localMillisOfDay(): Long

/**
 * Clock of the top bar and the player: Quicksand 26 px, "21:47" or "9:47 PM" ("Time format"). It
 * reads the time itself and updates every minute, so only the clock recomposes.
 */
@Composable
fun Clock(modifier: Modifier = Modifier) {
    BasicText(
        timeText(minuteOfDay()),
        modifier.padding(horizontal = 6.bp),
        style = Type.Clock,
        maxLines = 1,
    )
}

/** Minutes since local midnight, read again at each new minute. */
@Composable
internal fun minuteOfDay(): Int {
    val fixed = LocalClockMinute.current
    var millis by remember { mutableLongStateOf(localMillisOfDay()) }
    if (fixed == null) {
        LaunchedEffect(Unit) {
            while (true) {
                mainDelay(MILLIS_PER_MINUTE - millis % MILLIS_PER_MINUTE)
                millis = localMillisOfDay()
            }
        }
    }
    return fixed ?: (millis / MILLIS_PER_MINUTE).toInt()
}

/** [minuteOfDay] as the clocks write it with the setting "Time format": "21:47" or "9:47 PM". */
@Composable
internal fun timeText(minuteOfDay: Int): String =
    clockText(
        minuteOfDay,
        uses24Hour(),
        stringResource(Res.string.clock_am),
        stringResource(Res.string.clock_pm),
    )

/**
 * Whether [format], by default the setting "Time format", writes the time in 24-hour format here.
 */
@Composable
internal fun uses24Hour(format: TimeFormat = LocalDisplay.current.timeFormat): Boolean =
    when (format) {
        TimeFormat.System -> systemUses24Hour()
        TimeFormat.Hours24 -> true
        TimeFormat.Hours12 -> false
    }

/** [am] and [pm] are the string formats with the time as argument ("%1$s PM"). */
internal fun clockText(minuteOfDay: Int, h24: Boolean, am: String, pm: String): String {
    val h = minuteOfDay / 60
    val m = (minuteOfDay % 60).toString().padStart(2, '0')
    if (h24) return "${h.toString().padStart(2, '0')}:$m"
    return (if (h < 12) am else pm).replace("%1\$s", "${if (h % 12 == 0) 12 else h % 12}:$m")
}

/** Fixed time for screenshots, in minutes since midnight. */
internal val LocalClockMinute = staticCompositionLocalOf<Int?> { null }

private const val MILLIS_PER_MINUTE = 60_000L
