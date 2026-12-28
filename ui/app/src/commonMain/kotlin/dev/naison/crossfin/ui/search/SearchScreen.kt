package dev.naison.crossfin.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import dev.naison.crossfin.core.SearchKind
import dev.naison.crossfin.ui.FocusGone
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.ItemCardRow
import dev.naison.crossfin.ui.design.AnDown
import dev.naison.crossfin.ui.design.AnSearch
import dev.naison.crossfin.ui.design.Arrival
import dev.naison.crossfin.ui.design.BandBox
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Crossfade
import dev.naison.crossfin.ui.design.EpisodeCardPlaceholder
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.InBandBox
import dev.naison.crossfin.ui.design.Key
import dev.naison.crossfin.ui.design.Loadable
import dev.naison.crossfin.ui.design.LocalKeys
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.Message
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.NoScrollToFocus
import dev.naison.crossfin.ui.design.PosterCardPlaceholder
import dev.naison.crossfin.ui.design.ScreenMargin
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.TitledRowPlaceholder
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.arrive
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.ease
import dev.naison.crossfin.ui.design.normalCrossing
import dev.naison.crossfin.ui.design.rememberArrival
import dev.naison.crossfin.ui.design.sized
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.error_server_returned
import dev.naison.crossfin.ui.resources.search
import dev.naison.crossfin.ui.resources.search_delete
import dev.naison.crossfin.ui.resources.search_episodes
import dev.naison.crossfin.ui.resources.search_error_title
import dev.naison.crossfin.ui.resources.search_films
import dev.naison.crossfin.ui.resources.search_hint
import dev.naison.crossfin.ui.resources.search_none_text
import dev.naison.crossfin.ui.resources.search_none_title
import dev.naison.crossfin.ui.resources.search_people
import dev.naison.crossfin.ui.resources.search_searching
import dev.naison.crossfin.ui.resources.search_shows
import dev.naison.crossfin.ui.resources.search_space
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Search (boards SearchEmptyHint, SearchKeys, SearchDown, SearchNoneMsg, ShImg1, SeResult, SeLoad,
 * SeErr): the text typed in the centre of the top row, the app's own key grid at the left, the
 * results at the right. Opens with the focus on A; coming back with Back, on what was opened (board
 * NavBack). On a phone or a tablet: [TouchSearch].
 */
@Composable
fun SearchScreen(
    state: SearchUiState,
    actions: SearchActions,
    focus: FocusMemory = rememberFocusMemory(),
) {
    if (LocalTouch.current) return TouchSearch(state, actions)
    if (state.unreachable) {
        ServerError(actions::retry, actions::back)
    } else {
        var keysFocused by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxSize()) {
            TopBar(onBack = actions::back)
            QueryLine(state.query, cursor = keysFocused, Modifier.offset(712.bp, 50.bp))
            Keys(
                actions,
                focus,
                Modifier.offset(ScreenMargin, 134.bp).onFocusChanged { keysFocused = it.hasFocus },
            )
            val blank = state.query.isBlank()
            val arrival = rememberArrival(state.rows != null)
            // The first letter typed: at Normal the placeholders fade in over the hint
            // (AnSearchNorm).
            val wasBlank = remember { booleanArrayOf(blank) }
            val motion = LocalMotion.current
            val crossing =
                if (wasBlank[0] && !blank) motion.normalCrossing(AnSearch.NORMAL_PLACEHOLDERS)
                else null
            wasBlank[0] = blank
            Crossfade(state, { it.query.isBlank() }, crossing, Modifier.fillMaxSize()) { shown ->
                val rows = shown.rows
                if (shown.query.isBlank()) {
                    Hint(MESSAGE_PLACE)
                } else {
                    Loadable(
                        arrival,
                        rows != null,
                        Modifier.fillMaxSize(),
                        placeholder = { Loading() },
                    ) {
                        when {
                            rows == null -> Unit
                            shown.failed -> Failed(Modifier.arrive(arrival).then(MESSAGE_PLACE))
                            rows.isEmpty() ->
                                NoResults(
                                    shown.query.trim(),
                                    Modifier.arrive(arrival).then(MESSAGE_PLACE),
                                )
                            else -> Results(rows, arrival, actions, focus)
                        }
                    }
                }
            }
        }
    }
    val results =
        remember(state.rows) {
            state.rows?.flatMap { row -> row.cards.map { resultKey(row.kind, it) } }?.toSet()
        }
    FocusGone(focus, results) { focus.focus(results?.firstOrNull() ?: KEY_A) }
    LaunchedEffect(state.unreachable) {
        if (!state.unreachable && !focus.focus()) focus.focus(KEY_A)
    }
}

/**
 * The text typed, with the cursor while the focus is on the keys (boards SearchKeys, SeLoad,
 * SearchNoneMsg; not on SearchDown and ShImg1). Before typing, a grey "Search".
 */
@Composable
private fun QueryLine(query: String, cursor: Boolean, modifier: Modifier) {
    Row(
        modifier.size(496.bp, 64.bp).drawBehind {
            val line = 2.bp.toPx()
            drawRect(Colors.SearchLine, Offset(0f, size.height - line), Size(size.width, line))
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Search, 30.bp, Colors.Text)
        if (query.isEmpty()) {
            Cursor(cursor, Modifier.padding(start = 14.bp))
            BasicText(
                stringResource(Res.string.search),
                Modifier.padding(start = 8.bp),
                style =
                    Type.FormTitle.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = Colors.NoImageIcon,
                    ),
                maxLines = 1,
            )
        } else {
            // Longer than the line: its end shows and its start fades out (board SeLong).
            val textWidth = remember { IntArray(1) }
            // No-break spaces: a space at the end would otherwise not move the cursor.
            BasicText(
                query.replace(' ', '\u00A0'),
                Modifier.padding(start = 14.bp)
                    .weight(1f, fill = false)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        if (textWidth[0] > size.width) {
                            drawRect(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color.Black),
                                    0f,
                                    size.width * QUERY_FADE,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                    }
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val text =
                            measurable.measure(constraints.copy(maxWidth = Constraints.Infinity))
                        textWidth[0] = text.width
                        val width = minOf(text.width, constraints.maxWidth)
                        layout(width, text.height) { text.place(width - text.width, 0) }
                    },
                style = Type.FormTitle,
                maxLines = 1,
                softWrap = false,
            )
            Cursor(cursor, Modifier.padding(start = 6.bp))
        }
    }
}

@Composable
private fun Cursor(visible: Boolean, modifier: Modifier) {
    Box(modifier.size(3.bp, 40.bp).background(if (visible) Colors.RingEnd else Color.Transparent))
}

/**
 * A to Z, 1 to 0, Space and Delete, six keys a line. Coming back from the results puts the focus on
 * the key that had it. Down from the last line does nothing.
 */
@Composable
private fun Keys(actions: SearchActions, focus: FocusMemory, modifier: Modifier) {
    Column(
        modifier.focusRestorer().focusGroup(),
        verticalArrangement = Arrangement.spacedBy(8.bp),
    ) {
        KEYS.chunked(6).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.bp)) {
                line.forEach { key ->
                    Key(
                        key.toString(),
                        { actions.type(key.lowercase()) },
                        Modifier.width(76.bp).focusMemory(focus, gridKey(key)),
                    )
                }
            }
        }
        Row(
            Modifier.focusProperties { down = FocusRequester.Cancel },
            horizontalArrangement = Arrangement.spacedBy(8.bp),
        ) {
            Key(
                stringResource(Res.string.search_space),
                { actions.type(" ") },
                Modifier.width(WIDE_KEY).focusMemory(focus, SPACE),
                wide = true,
            )
            Key(
                stringResource(Res.string.search_delete),
                actions::delete,
                Modifier.width(WIDE_KEY).focusMemory(focus, DELETE),
                wide = true,
            )
        }
    }
}

/** Board SearchEmptyHint. */
@Composable
internal fun Hint(modifier: Modifier) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(24.bp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Search, 72.bp, Colors.NoImageIcon)
        BasicText(
            stringResource(Res.string.search_hint),
            style =
                if (LocalPhone.current)
                    Type.Body.sized(16, 24)
                        .copy(color = Colors.TextSecondary, textAlign = TextAlign.Center)
                else Type.CarouselSummary.copy(color = Colors.TextSecondary),
            maxLines = if (LocalPhone.current) 3 else 1,
        )
    }
}

/** Board SearchNoneMsg. */
@Composable
internal fun NoResults(query: String, modifier: Modifier) {
    Message(
        Icons.NoResults,
        stringResource(Res.string.search_none_title, query),
        stringResource(Res.string.search_none_text),
        modifier,
        boxed = true,
    )
}

/** Board SeErr. */
@Composable
internal fun Failed(modifier: Modifier) {
    Message(
        Icons.Failure,
        stringResource(Res.string.search_error_title),
        stringResource(Res.string.error_server_returned),
        modifier,
        boxed = true,
    )
}

/** Board SeLoad: two rows of grey posters, then a row of grey episodes. */
@Composable
private fun Loading() {
    val label = stringResource(Res.string.search_searching)
    InBandBox(BAND_BOX) {
        Column(
            Modifier.offset(680.bp, 134.bp).semantics { contentDescription = label },
            verticalArrangement = Arrangement.spacedBy(36.bp),
        ) {
            // Each row stays until the row of results at its place has faded in (AnSearchNorm).
            TitledRowPlaceholder(130, 6, delay = { 0 }) { PosterCardPlaceholder(padded = true) }
            TitledRowPlaceholder(170, 6, delay = { AnSearch.NORMAL_ROW_GAP }) {
                PosterCardPlaceholder(padded = true)
            }
            TitledRowPlaceholder(160, 4, delay = { 2 * AnSearch.NORMAL_ROW_GAP }) {
                EpisodeCardPlaceholder()
            }
        }
    }
}

/**
 * Films, TV shows, Episodes, People. The row with the focus is at the top, under the query line
 * (boards SeResult, SearchDown); nothing of the rows above shows.
 */
@Composable
private fun Results(
    rows: List<ResultRow>,
    arrival: Arrival,
    actions: SearchActions,
    focus: FocusMemory,
) {
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val nested = LocalBringIntoViewSpec.current
    val motion = LocalMotion.current
    val keys = LocalKeys.current
    // The row with the focus comes to the top: it slides there at Normal after an arrow key
    // (AnDown).
    val showRow: (Int) -> Unit = { i ->
        val offset = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == i }?.offset
        val animated = motion == Motion.Normal && keys.arrowMove()
        scope.launch {
            if (animated && offset != null)
                list.animateScrollBy(offset.toFloat(), ease(AnDown.NORMAL))
            else list.scrollToItem(i)
        }
    }
    Box(
        Modifier.fillMaxSize()
            .drawWithContent {
                clipRect(left = RESULTS_CLIP.toPx(), top = RESULTS_TOP.toPx()) {
                    this@drawWithContent.drawContent()
                }
            }
            // The rows start one screen margin left of the board's results, like the rows of Home.
            .padding(start = 584.bp),
    ) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides NoScrollToFocus) {
            LazyColumn(
                Modifier.fillMaxSize(),
                list,
                // Room under the last row, so that it can also scroll to the top: the rest of the
                // screen's 1080 px.
                contentPadding = PaddingValues(top = RESULTS_TOP, bottom = 1080.bp - RESULTS_TOP),
                verticalArrangement = Arrangement.spacedBy(36.bp),
            ) {
                itemsIndexed(rows, { _, row -> row.kind }) { i, row ->
                    CompositionLocalProvider(LocalBringIntoViewSpec provides nested) {
                        // The rows arrive one after the other (AnSearchNorm).
                        ResultsRow(
                            row,
                            actions,
                            focus,
                            Modifier.arrive(arrival, AnSearch.NORMAL_ROW_GAP * i).onFocusChanged {
                                if (it.hasFocus) showRow(i)
                            },
                        )
                    }
                }
            }
        }
    }
}

/** A row of results: its title with the count, then its cards. */
@Composable
internal fun ResultsRow(
    row: ResultRow,
    actions: SearchActions,
    focus: FocusMemory,
    modifier: Modifier,
) {
    val title =
        stringResource(
            when (row.kind) {
                SearchKind.Films -> Res.string.search_films
                SearchKind.Shows -> Res.string.search_shows
                SearchKind.Episodes -> Res.string.search_episodes
                SearchKind.People -> Res.string.search_people
            },
        )
    ItemCardRow(
        title,
        row.count,
        row.cards,
        { _, card -> resultKey(row.kind, card) },
        focus,
        actions::open,
        modifier,
    )
}

private fun resultKey(kind: SearchKind, card: ItemCard) = "$kind:${card.id}"

/** Where a message shows in place of the results (board SearchNoneMsg). */
private val MESSAGE_PLACE = Modifier.offset(676.bp, 134.bp).size(1148.bp, 592.bp)

private fun gridKey(key: Char) = "key:$key"

internal val KEY_A = gridKey('A')
private const val SPACE = "space"
private const val DELETE = "delete"

private const val KEYS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ1234567890"
private val WIDE_KEY = 244.bp
private val RESULTS_TOP = 134.bp

/** The box the loading band crosses, in board px (AnSearchNorm). */
private val BAND_BOX = BandBox(640f, 100f, 1280f, 980f)

/** Left edge of what the results draw: between the keys (592 px) and the first card's glow. */
private val RESULTS_CLIP = 600.bp

/** Share of the query line that fades at its start when the text is longer (board SeLong): 14 %. */
private const val QUERY_FADE = 0.14f
