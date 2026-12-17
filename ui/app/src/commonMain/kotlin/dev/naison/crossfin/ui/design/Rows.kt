package dev.naison.crossfin.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
    Row(modifier) {
        BasicText(title, Modifier.alignByBaseline(), style = if (small) Type.RowTitleSmall else Type.RowTitle, maxLines = 1)
        if (count != null) {
            BasicText(
                count.toString(),
                Modifier.padding(start = 8.bp).alignByBaseline(),
                style = Type.RowCount.copy(color = Colors.TextSecondary),
            )
        }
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

/**
 * Grid of posters (library). Items need a stable [key]. The grid clips its content: by default it
 * keeps [FocusRoom] above and below the posters for the focus glow, so place it that much higher
 * than the first row on the board. Coming back to the grid puts the focus on the poster that had it.
 */
@Composable
fun <T> PosterGrid(
    items: List<T>,
    key: (T) -> Any,
    modifier: Modifier = Modifier,
    size: PosterSize = PosterSize.Grid,
    contentPadding: PaddingValues = PaddingValues(vertical = FocusRoom),
    state: LazyGridState = rememberLazyGridState(),
    item: @Composable (T) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.FixedSize(size.width.bp),
        modifier = modifier.focusRestorer(),
        state = state,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(20.bp),
        verticalArrangement = Arrangement.spacedBy(26.bp),
    ) {
        items(items, key) { item(it) }
    }
}
