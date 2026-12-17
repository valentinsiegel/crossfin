package dev.naison.crossfin.ui.design

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.clock_am
import dev.naison.crossfin.ui.resources.clock_pm
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Setting "Time format": Same as the TV (default), 24-hour, 12-hour. */
enum class TimeFormat { System, Hours24, Hours12 }

/** Whether the TV's own setting is 24-hour. */
@Composable
internal expect fun systemUses24Hour(): Boolean

/** Milliseconds since local midnight, now. */
internal expect fun localMillisOfDay(): Long

/** The current time as the clock shows it ("21:47", "9:47 PM"), updated every minute. */
@Composable
fun clockText(format: TimeFormat): String {
    var millis by remember { mutableLongStateOf(localMillisOfDay()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(MILLIS_PER_MINUTE - millis % MILLIS_PER_MINUTE)
            millis = localMillisOfDay()
        }
    }
    val h24 = when (format) {
        TimeFormat.System -> systemUses24Hour()
        TimeFormat.Hours24 -> true
        TimeFormat.Hours12 -> false
    }
    val minute = (millis / MILLIS_PER_MINUTE).toInt()
    val h = minute / 60
    val m = (minute % 60).toString().padStart(2, '0')
    if (h24) return "${h.toString().padStart(2, '0')}:$m"
    val time = "${if (h % 12 == 0) 12 else h % 12}:$m"
    return stringResource(if (h < 12) Res.string.clock_am else Res.string.clock_pm, time)
}

/** Clock of the top bar and the player: Quicksand 26 px. */
@Composable
fun Clock(text: String, modifier: Modifier = Modifier) {
    BasicText(text, modifier.padding(horizontal = 6.bp), style = Type.Clock, maxLines = 1)
}

private const val MILLIS_PER_MINUTE = 60_000L
