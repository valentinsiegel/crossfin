package dev.naison.crossfin.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.focus.focusRestorer

/** Left and right margin of the screens: 96 px. */
val ScreenMargin = 96.bp

/** Room a focused card needs around it for its enlargement, ring and glow, inside a clipping list. */
val FocusRoom = 60.bp

/**
 * Row title and an optional [count] in grey ("Films 11"). [small]: the smaller titles of the show
 * detail ("Cast", "Guests in this episode").
 */
@Composable
fun RowTitle(title: String, modifier: Modifier = Modifier, count: Int? = null, small: Boolean = false) {
    val style = if (small) Type.RowTitleSmall else Type.RowTitle
    // The boards write "Films <span margin-left 8px>8</span>": a space of the title's font, then 8 px.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val space = remember(measurer, style, density) {
        with(density) { (measurer.measure("a a", style).size.width - measurer.measure("aa", style).size.width).toDp() }
    }
    Row(modifier) {
        BasicText(title, Modifier.alignByBaseline(), style = style, maxLines = 1)
        if (count != null) {
            BasicText(
                count.toString(),
                Modifier.padding(start = space + 8.bp).alignByBaseline(),
                // The count's line has the title's height, as in the boards' CSS, which makes the row
                // a little taller than the title alone.
                style = Type.RowCount.copy(
                    color = Colors.TextSecondary,
                    lineHeight = style.lineHeight,
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                ),
            )
        }
    }
}

/** Loading placeholder of a [TitledRow]: a grey title [titleWidth] px wide over [cards]. [small]: as on [TitledRow]. */
@Composable
fun TitledRowPlaceholder(titleWidth: Int, modifier: Modifier = Modifier, small: Boolean = false, cards: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(if (small) 12.bp else 16.bp)) {
        Box(Modifier.height(if (small) 36.bp else 42.bp), contentAlignment = Alignment.CenterStart) {
            Placeholder(titleWidth.bp, if (small) 22.bp else 24.bp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) { cards() }
    }
}

/**
 * Titled row of cards that scrolls sideways. Items need a stable [key]. Coming back to the row
 * puts the focus on the card that had it.
 */
@Composable
fun <T> TitledRow(
    title: String,
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    count: Int? = null,
    small: Boolean = false,
    state: LazyListState = rememberLazyListState(),
    item: @Composable (T) -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(if (small) 12.bp else 16.bp)) {
        RowTitle(title, Modifier.padding(start = ScreenMargin), count, small)
        LazyRow(
            Modifier.focusRestorer(),
            state = state,
            contentPadding = PaddingValues(horizontal = ScreenMargin),
            horizontalArrangement = Arrangement.spacedBy(20.bp),
        ) {
            items(items, key) { item(it) }
        }
    }
}
