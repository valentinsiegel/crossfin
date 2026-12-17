package dev.naison.crossfin.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import dev.naison.crossfin.core.SearchKind
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.EpisodeCard
import dev.naison.crossfin.ui.design.EpisodeCardPlaceholder
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.Key
import dev.naison.crossfin.ui.design.PersonCard
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.PosterCard
import dev.naison.crossfin.ui.design.PosterCardPlaceholder
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.TimeFormat
import dev.naison.crossfin.ui.design.TitledRow
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.search
import dev.naison.crossfin.ui.resources.search_delete
import dev.naison.crossfin.ui.resources.search_episodes
import dev.naison.crossfin.ui.resources.search_films
import dev.naison.crossfin.ui.resources.search_hint
import dev.naison.crossfin.ui.resources.search_none_text
import dev.naison.crossfin.ui.resources.search_none_title
import dev.naison.crossfin.ui.resources.search_people
import dev.naison.crossfin.ui.resources.search_searching
import dev.naison.crossfin.ui.resources.search_shows
import dev.naison.crossfin.ui.resources.search_space
import dev.naison.crossfin.ui.resources.season_episode
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Search (boards SearchEmptyHint, SearchKeys, SearchDown, SearchNoneMsg, ShImg1, SeResult, SeLoad):
 * the app's own key grid at the left, the results at the right. Opens with the focus on A; coming
 * back with Back, on what was opened (board NavBack).
 */
@Composable
fun SearchScreen(state: SearchUiState, actions: SearchActions, onBack: () -> Unit, focus: FocusMemory = rememberFocusMemory(KEY_A)) {
    if (state.unreachable) {
        ServerError(actions::retry, onBack)
    } else {
        var keysFocused by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxSize()) {
            TopBar(TimeFormat.System, onBack = onBack)
            QueryLine(state.query, cursor = keysFocused, Modifier.offset(96.bp, 134.bp))
            Keys(actions, focus, Modifier.offset(96.bp, 230.bp).onFocusChanged { keysFocused = it.hasFocus })
            val rows = state.rows
            when {
                state.query.isBlank() -> Hint()
                rows == null -> Loading()
                rows.isEmpty() -> NoResults(state.query.trim())
                else -> Results(rows, actions, focus)
            }
        }
    }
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
            drawRect(LINE, Offset(0f, size.height - line), Size(size.width, line))
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Search, 30.bp, Colors.Text)
        if (query.isEmpty()) {
            Cursor(cursor, Modifier.padding(start = 14.bp))
            BasicText(
                stringResource(Res.string.search),
                Modifier.padding(start = 8.bp),
                style = Type.FormTitle.copy(fontWeight = FontWeight.SemiBold, color = HINT),
                maxLines = 1,
            )
        } else {
            // Longer than the line: its end shows and its start fades out (board SeLong).
            val textWidth = remember { IntArray(1) }
            // No-break spaces: a space at the end would otherwise not move the cursor.
            BasicText(
                query.replace(' ', '\u00A0'),
                Modifier
                    .padding(start = 14.bp)
                    .weight(1f, fill = false)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        if (textWidth[0] > size.width) {
                            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, size.width * QUERY_FADE), blendMode = BlendMode.DstIn)
                        }
                    }
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val text = measurable.measure(constraints.copy(maxWidth = Constraints.Infinity))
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
    Column(modifier.focusRestorer().focusGroup(), verticalArrangement = Arrangement.spacedBy(8.bp)) {
        KEYS.chunked(6).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.bp)) {
                line.forEach { key ->
                    Key(key.toString(), { actions.type(key.lowercase()) }, Modifier.width(76.bp).focusMemory(focus, "key:$key"))
                }
            }
        }
        Row(Modifier.focusProperties { down = FocusRequester.Cancel }, horizontalArrangement = Arrangement.spacedBy(8.bp)) {
            Key(stringResource(Res.string.search_space), { actions.type(" ") }, Modifier.width(WIDE_KEY).focusMemory(focus, SPACE), wide = true)
            Key(stringResource(Res.string.search_delete), actions::delete, Modifier.width(WIDE_KEY).focusMemory(focus, DELETE), wide = true)
        }
    }
}

/** Board SearchEmptyHint. */
@Composable
private fun Hint() {
    Column(
        Modifier.offset(676.bp, 134.bp).size(1148.bp, 592.bp),
        verticalArrangement = Arrangement.spacedBy(24.bp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Search, 72.bp, HINT)
        BasicText(stringResource(Res.string.search_hint), style = Type.HeroSummary.copy(color = Colors.TextSecondary), maxLines = 1)
    }
}

/** Board SearchNoneMsg. */
@Composable
private fun NoResults(query: String) {
    Column(
        Modifier.offset(676.bp, 134.bp).size(1148.bp, 592.bp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.NoResults, 96.bp, Colors.TextSecondary)
        BasicText(
            stringResource(Res.string.search_none_title, query),
            Modifier.padding(top = 28.bp),
            style = Type.ErrorTitle.copy(textAlign = TextAlign.Center),
        )
        BasicText(
            stringResource(Res.string.search_none_text),
            Modifier.padding(top = 14.bp),
            style = Type.Body.copy(color = Colors.TextSecondary),
            maxLines = 1,
        )
    }
}

/** Board SeLoad: two rows of grey posters, then a row of grey episodes. */
@Composable
private fun Loading() {
    val label = stringResource(Res.string.search_searching)
    Column(
        Modifier.offset(680.bp, 134.bp).semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(36.bp),
    ) {
        LoadingRow(130) { repeat(6) { PosterCardPlaceholder(padded = true) } }
        LoadingRow(170) { repeat(6) { PosterCardPlaceholder(padded = true) } }
        LoadingRow(160) { repeat(4) { EpisodeCardPlaceholder() } }
    }
}

@Composable
private fun LoadingRow(titleWidth: Int, cards: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.bp)) {
        Box(Modifier.height(42.bp), contentAlignment = Alignment.CenterStart) { Placeholder(titleWidth.bp, 24.bp) }
        Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) { cards() }
    }
}

/**
 * Films, TV shows, Episodes, People. The row with the focus is at the top, under the query line
 * (boards SeResult, SearchDown); nothing of the rows above shows.
 */
@Composable
private fun Results(rows: List<ResultRow>, actions: SearchActions, focus: FocusMemory) {
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val nested = LocalBringIntoViewSpec.current
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .drawWithContent { clipRect(left = RESULTS_CLIP.toPx(), top = RESULTS_TOP.toPx()) { this@drawWithContent.drawContent() } }
            // The rows start one screen margin left of the board's results, like the rows of Home.
            .padding(start = 584.bp),
    ) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides NoScroll) {
            LazyColumn(
                Modifier.fillMaxSize(),
                list,
                // Room under the last row, so that it can also scroll to the top.
                contentPadding = PaddingValues(top = RESULTS_TOP, bottom = maxHeight - RESULTS_TOP),
                verticalArrangement = Arrangement.spacedBy(36.bp),
            ) {
                itemsIndexed(rows, { _, row -> row.kind }) { i, row ->
                    CompositionLocalProvider(LocalBringIntoViewSpec provides nested) {
                        ResultsRow(row, actions, focus, Modifier.onFocusChanged { if (it.hasFocus) scope.launch { list.scrollToItem(i) } })
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultsRow(row: ResultRow, actions: SearchActions, focus: FocusMemory, modifier: Modifier) {
    val title = stringResource(
        when (row.kind) {
            SearchKind.Movies -> Res.string.search_films
            SearchKind.Shows -> Res.string.search_shows
            SearchKind.Episodes -> Res.string.search_episodes
            SearchKind.People -> Res.string.search_people
        },
    )
    TitledRow(title, row.cards, { it.id }, modifier, count = row.count) { card ->
        val cardModifier = Modifier.focusMemory(focus, "${row.kind}:${card.id}")
        val open = { actions.open(card) }
        when (row.kind) {
            SearchKind.Movies -> PosterCard(card.name, card.image, ImageKind.Film, open, cardModifier, watched = card.watched, padded = true)
            SearchKind.Shows -> PosterCard(card.name, card.image, ImageKind.Show, open, cardModifier, watched = card.watched, remaining = card.remaining, padded = true)
            SearchKind.Episodes -> EpisodeCard(episodeTitle(card), card.showName, card.image, open, cardModifier, watched = card.watched)
            SearchKind.People -> PersonCard(card.name, null, card.image, open, cardModifier)
        }
    }
}

/** "S1 E3 · Black Spots in the Garage". */
@Composable
private fun episodeTitle(card: ResultCard): String {
    val number = if (card.season != null && card.episode != null) stringResource(Res.string.season_episode, card.season, card.episode) else null
    return listOfNotNull(number, card.name).joinToString(" · ")
}

/** The results column scrolls only when a row takes the focus. */
private object NoScroll : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = 0f
}

internal const val KEY_A = "key:A"
private const val SPACE = "space"
private const val DELETE = "delete"

private const val KEYS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ1234567890"
private val WIDE_KEY = 244.bp
private val RESULTS_TOP = 134.bp

/** Left edge of what the results draw: between the keys (592 px) and the first card's glow. */
private val RESULTS_CLIP = 600.bp
private val LINE = Color(0x4DFFFFFF)
private val HINT = Color(0xFF7A7A7A)

/** Share of the query line that fades at its start when the text is longer (board SeLong): 14 %. */
private const val QUERY_FADE = 0.14f
