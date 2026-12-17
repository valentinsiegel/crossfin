package dev.naison.crossfin.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.clock_am
import dev.naison.crossfin.ui.resources.clock_pm
import dev.naison.crossfin.ui.resources.runtime_hours_minutes
import dev.naison.crossfin.ui.resources.runtime_minutes
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

/** Picture of a show or film detail: 1280 × 720 px at the top right, faded to black at its left and bottom. */
@Composable
fun BoxScope.DetailBackdrop(url: String?) {
    Box(Modifier.align(Alignment.TopEnd).wrapContentHeight(Alignment.Top, unbounded = true).size(1280.bp, 720.bp).background(BACKDROP)) {
        if (url != null) AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black, 0.25f to Color(0xD9000000), 0.65f to Color.Transparent)))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(300.bp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black))))
    }
}

/** The title beside Back once a detail screen is scrolled down (boards DetailCast, PersonDown). */
@Composable
fun BarTitle(title: String) {
    BasicText(
        title,
        // Up to the clock, whose widest text ("12:59 PM") ends the bar.
        Modifier.offset(x = 172.bp, y = 54.bp).widthIn(max = 1400.bp),
        style = Type.BarTitle,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Rows one under the other, [gap] apart, with row [first] at the top: the rows before it are placed
 * above the top, where the parent's clip hides them, and keep their place for the focus.
 */
@Composable
fun RowStack(first: Int, gap: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val placeables = measurables.map { it.measure(Constraints(maxWidth = constraints.maxWidth)) }
        val space = gap.roundToPx()
        val tops = placeables.runningFold(0) { y, p -> y + p.height + space }
        val shift = tops.getOrElse(first) { 0 }
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeables.forEachIndexed { i, p -> p.place(0, tops[i] - shift) }
        }
    }
}

/** "2 h 52 min", "22 min". */
@Composable
fun durationText(duration: Duration): String {
    val minutes = duration.inWholeMinutes.toInt()
    return if (minutes >= 60) stringResource(Res.string.runtime_hours_minutes, minutes / 60, minutes % 60)
    else stringResource(Res.string.runtime_minutes, minutes)
}

/** A position in a video: "9:14", "1:00:33". */
fun positionText(position: Duration): String {
    val seconds = position.inWholeSeconds
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = (seconds % 60).toString().padStart(2, '0')
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$s" else "$m:$s"
}

/** The time of day [remaining] from now, as the clock writes it with [format]: "23:45", "11:45 PM". */
@Composable
fun timeAfter(remaining: Duration, format: TimeFormat): String {
    val now = LocalClockMinute.current ?: (localMillisOfDay() / 60_000).toInt()
    val h24 = when (format) {
        TimeFormat.System -> systemUses24Hour()
        TimeFormat.Hours24 -> true
        TimeFormat.Hours12 -> false
    }
    val minute = ((now + remaining.inWholeMinutes) % MINUTES_PER_DAY).toInt()
    return clockText(minute, h24, stringResource(Res.string.clock_am), stringResource(Res.string.clock_pm))
}

private const val MINUTES_PER_DAY = 24 * 60

private val BACKDROP = Color(0xFF141414)
