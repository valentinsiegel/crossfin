package dev.naison.crossfin.ui.design

import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle

/** Left and right margin of the screens: 96 px. */
val ScreenMargin = 96.bp

/**
 * Room a focused card needs around it for its enlargement, ring and glow, inside a clipping list.
 */
val FocusRoom = 60.bp

/**
 * Row title and an optional [count] in grey ("Films 11"). [small]: the smaller titles of the show
 * detail ("Cast", "Guests in this episode"). On a phone every row title has one size (PhNavA).
 */
@Composable
fun RowTitle(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    small: Boolean = false,
) {
    val phone = LocalPhone.current
    val style =
        when {
            phone -> Type.RowTitle.sized(20, 26)
            small -> Type.RowTitleSmall
            else -> Type.RowTitle
        }
    // The boards write "Films <span margin-left 8px>8</span>": a space of the title's font, then 8
    // px.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val space =
        remember(measurer, style, density) {
            with(density) {
                (measurer.measure("a a", style).size.width -
                        measurer.measure("aa", style).size.width)
                    .toDp()
            }
        }
    Row(modifier) {
        BasicText(title, Modifier.alignByBaseline(), style = style, maxLines = 1)
        if (count != null) {
            BasicText(
                count.toString(),
                Modifier.padding(start = if (phone) 6.tdp else space + 8.bp).alignByBaseline(),
                // The count's line has the title's height, as in the boards' CSS, which makes the
                // row a little taller than the title alone.
                style =
                    (if (phone) Type.RowCount.sized(15) else Type.RowCount).copy(
                        color = Colors.TextSecondary,
                        lineHeight = style.lineHeight,
                        lineHeightStyle =
                            LineHeightStyle(
                                LineHeightStyle.Alignment.Center,
                                LineHeightStyle.Trim.None,
                            ),
                    ),
            )
        }
    }
}

/**
 * Loading placeholder of a [TitledRow]: a grey title [titleWidth] px wide over [count] [card]s.
 * [small]: as on [TitledRow]. Under the arriving row, the title and card i stay until the part that
 * arrives [delay] (of 0, of i) ms after the top part has faded in ([LeaveAfter]); by default, as
 * the title and the cards of a [TitledRow].
 */
@Composable
fun TitledRowPlaceholder(
    titleWidth: Int,
    count: Int,
    modifier: Modifier = Modifier,
    small: Boolean = false,
    delay: (Int) -> Int = AnLoad::cardDelay,
    card: @Composable () -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(titleGap(small))) {
        LeaveAfter(delay(0)) {
            Box(
                Modifier.height(if (small) 36.bp else 42.bp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Placeholder(titleWidth.bp, if (small) 22.bp else 24.bp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(cardGap())) {
            repeat(count) { LeaveAfter(delay(it), card) }
        }
    }
}

/**
 * Titled row of cards that scrolls sideways by one card when the focus would leave the screen
 * ([RowScroller]). Items need a stable [key]. Coming back to the row puts the focus on the card
 * that had it. With [arrival], the title and the cards fade in from left to right as they arrive
 * (AnLoadNorm). [onTitle]: a tap on the title, which then has an arrow (Home of a tablet, TbLHome).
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
    arrival: Arrival? = null,
    onTitle: (() -> Unit)? = null,
    item: @Composable (T) -> Unit,
) {
    val margin = screenMargin()
    val touch = LocalTouch.current
    val arrive = { i: Int ->
        if (arrival != null) Modifier.arrive(arrival, AnLoad.cardDelay(i)) else Modifier
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(titleGap(small))) {
        Row(
            arrive(0)
                .padding(start = margin)
                .then(if (onTitle != null) Modifier.tap(onClick = onTitle) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowTitle(title, count = count, small = small)
            if (onTitle != null) {
                if (LocalPhone.current)
                    Icon(
                        Icons.ChevronRight,
                        18.tdp,
                        Colors.TextSecondary,
                        Modifier.padding(start = 6.tdp),
                    )
                else Icon(Icons.ChevronRight, 30.bp, Colors.Text, Modifier.padding(start = 9.bp))
            }
        }
        val scroller = rememberRowScroller(state)
        // The key of the card that has the focus: when the items change under it (the card played
        // comes first in "Continue watching"), that card stays where it is on screen, then the row
        // moves for it as for a focus move.
        val focused = remember { arrayOf<Any?>(null) }
        val shown = remember { arrayOf<List<T>?>(null) }
        if (shown[0] != items) {
            scroller.keep(items.map(key), focused[0])
            // By touch no focus brings the row to a card: a row at its start stays there when a
            // card
            // arrives before the first one (the title played last).
            if (touch && !state.canScrollBackward) state.requestScrollToItem(0)
            shown[0] = items
        }
        LaunchedEffect(items) { scroller.changed(items.map(key)) { focused[0] } }
        CompositionLocalProvider(LocalBringIntoViewSpec provides NoScrollToFocus) {
            LazyRow(
                Modifier.focusRestorer(),
                state = state,
                contentPadding = PaddingValues(horizontal = margin),
                horizontalArrangement = Arrangement.spacedBy(cardGap()),
            ) {
                itemsIndexed(items, { _, it -> key(it) }) { i, it ->
                    val stacking = remember { Stacking() }
                    CompositionLocalProvider(LocalStacking provides stacking) {
                        Box(
                            Modifier.stacked(stacking).then(arrive(i)).onFocusChanged { focus ->
                                if (focus.hasFocus) {
                                    focused[0] = key(it)
                                    scroller.focus(i)
                                } else if (focused[0] == key(it)) {
                                    focused[0] = null
                                }
                            },
                        ) {
                            item(it)
                        }
                    }
                }
            }
        }
    }
}

/** Space between the title of a row and its cards, in a row and in its placeholder. */
@Composable
private fun titleGap(small: Boolean) =
    when {
        LocalPhone.current -> 10.tdp
        small -> 12.bp
        else -> 16.bp
    }

/** Space between two cards of a row, in a row and in its placeholder. */
@Composable private fun cardGap() = if (LocalPhone.current) 12.tdp else 20.bp
