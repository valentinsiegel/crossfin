package dev.naison.crossfin.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.runtime_hours_minutes
import dev.naison.crossfin.ui.resources.runtime_minutes
import dev.naison.crossfin.ui.resources.season_episode
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import org.jetbrains.compose.resources.stringResource

/**
 * Backdrop of the Home carousel and the detail screens: 1280 × 720 px at the top right, faded to
 * black at its left and over its last [bottomFade] px (Home 260, detail screens 300). [model] is
 * what Coil loads; grey while it loads or without one, as with "Background images" off. A late
 * picture fades in ([LateFade]).
 */
@Composable
fun BoxScope.Backdrop(model: String?, bottomFade: Int = 300) =
    Backdrop(bottomFade) {
        if (model != null && LocalDisplay.current.backgroundImages) {
            val fade = rememberLateFade(model)
            AsyncImage(
                model,
                null,
                Modifier.fillMaxSize().then(fade.modifier),
                contentScale = ContentScale.Crop,
                onSuccess = fade::arrived,
            )
        }
    }

/** [Backdrop] with its [image] drawn by the caller (the carousel's), inside the backdrop's box. */
@Composable
fun BoxScope.Backdrop(bottomFade: Int, image: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier.align(Alignment.TopEnd)
            .wrapContentHeight(Alignment.Top, unbounded = true)
            .size(1280.bp, 720.bp)
            .clipToBounds()
            .background(Colors.Backdrop),
    ) {
        image()
        Box(
            Modifier.fillMaxSize().background(BACKDROP_LEFT),
        )
        Box(
            Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(bottomFade.bp)
                .background(BACKDROP_BOTTOM),
        )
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
 * A row of [FocusRows]. [content] puts the given modifier on each of its cards: it moves the focus
 * between rows.
 */
class FocusRow(val key: Any, val content: @Composable (moves: Modifier) -> Unit)

/**
 * Rows of cards under the header of a detail screen, from [top] px, [first] at the top: the rows
 * before it go up behind a clip and keep their place for the focus (boards DetailGuests,
 * PersonDown). Up from the first row goes to [above], if given. [onFocus] tells the row with the
 * focus, or null.
 */
@Composable
fun FocusRows(
    rows: List<FocusRow>,
    top: Int,
    first: Int,
    above: FocusRequester?,
    onFocus: (Int?) -> Unit,
) {
    val requesters = remember { HashMap<Any, FocusRequester>() }
    val requester = { key: Any -> requesters.getOrPut(key) { FocusRequester() } }
    // Room above the rows for the focus ring of their cards; the glow above is cut. The cut moves
    // with the rows when [top] changes (AnDown).
    val edge = rememberSlide()
    Box(
        Modifier.fillMaxSize()
            .drawWithContent {
                clipRect(top = (top - ROWS_CLIP_ROOM).bp.toPx() + edge.offset) {
                    this@drawWithContent.drawContent()
                }
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    edge.moveTo((top - ROWS_CLIP_ROOM).bp.toPx())
                    placeable.place(0, 0)
                }
            }
            .onFocusChanged { if (!it.hasFocus) onFocus(null) },
    ) {
        RowStack(first, top, 36.bp, rememberSlide(), Modifier.padding(top = top.bp)) {
            rows.forEachIndexed { i, row ->
                val up = if (i == 0) above else requester(rows[i - 1].key)
                val down = rows.getOrNull(i + 1)?.let { requester(it.key) }
                val moves =
                    remember(up, down) {
                        Modifier.focusProperties {
                            if (up != null) this.up = up
                            if (down != null) this.down = down
                        }
                    }
                Box(
                    Modifier.focusRequester(requester(row.key)).onFocusChanged {
                        if (it.hasFocus) onFocus(i)
                    },
                ) {
                    row.content(moves)
                }
            }
        }
    }
}

/**
 * Rows one under the other, [gap] apart, with row [first] at the top and the rows before it above
 * the top. A change of [first] or of the stack's [top] (board px) slides the rows ([slide],
 * AnDown).
 */
@Composable
private fun RowStack(
    first: Int,
    top: Int,
    gap: Dp,
    slide: Slide,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        val placeables = measurables.map {
            it.measure(Constraints(maxWidth = constraints.maxWidth))
        }
        val space = gap.roundToPx()
        val tops = placeables.runningFold(0) { y, p -> y + p.height + space }
        val shift = tops.getOrElse(first) { 0 }
        layout(constraints.maxWidth, constraints.maxHeight) {
            slide.moveTo(top.bp.toPx() - shift)
            placeables.forEachIndexed { i, p ->
                p.placeWithLayer(0, tops[i] - shift) { translationY = slide.offset }
            }
        }
    }
}

/**
 * [duration] in whole minutes, rounded to the nearest: the same rounding for every length on
 * screen.
 */
fun Duration.roundedMinutes(): Int = (this + 30.seconds).inWholeMinutes.toInt()

/** "2 h 52 min", "22 min". */
@Composable
fun durationText(duration: Duration): String {
    val minutes = duration.roundedMinutes()
    return if (minutes >= 60)
        stringResource(Res.string.runtime_hours_minutes, minutes / 60, minutes % 60)
    else stringResource(Res.string.runtime_minutes, minutes)
}

/** "S1 E7 · VII.", "S1 E7" before the name is known, or the name alone. */
@Composable
fun episodeLine(season: Int?, number: Int?, name: String?): String? =
    when {
        season != null && number != null ->
            stringResource(Res.string.season_episode, season, number) +
                (name?.let { " · $it" } ?: "")
        else -> name
    }

/** A position in a video: "9:14", "1:00:33". */
fun positionText(position: Duration): String {
    val seconds = position.inWholeSeconds
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = (seconds % 60).toString().padStart(2, '0')
    return if (h > 0) "$h:${m.toString().padStart(2, '0')}:$s" else "$m:$s"
}

/** The time left at [position] of a video of [duration]: "−38:25", "−1:59:31" (PlControls). */
fun remainingText(position: Duration, duration: Duration): String {
    // In whole seconds, as the position beside it: both change at the same time.
    val left = (duration.inWholeSeconds - position.inWholeSeconds).coerceAtLeast(0)
    return "−${positionText(left.seconds)}"
}

/**
 * The time of day [remaining] from now, as the clocks write it: "23:45", "11:45 PM". It moves with
 * the clock.
 */
@Composable
fun timeAfter(remaining: Duration): String =
    timeText(((minuteOfDay() + remaining.roundedMinutes()) % MINUTES_PER_DAY))

private const val MINUTES_PER_DAY = 24 * 60

/** The fades of a backdrop to black: at its left, and at its bottom. */
private val BACKDROP_LEFT =
    Brush.horizontalGradient(
        0f to Color.Black,
        0.25f to Colors.BackdropShade,
        0.65f to Color.Transparent,
    )
private val BACKDROP_BOTTOM = Brush.verticalGradient(listOf(Color.Transparent, Color.Black))

private const val ROWS_CLIP_ROOM = 24
