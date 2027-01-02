package dev.naison.crossfin.ui.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.coerceAtLeast
import dev.naison.crossfin.core.LibrarySort
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.design.AnRail
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.Crossfade
import dev.naison.crossfin.ui.design.EventToast
import dev.naison.crossfin.ui.design.Island
import dev.naison.crossfin.ui.design.IslandTab
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.PosterCard
import dev.naison.crossfin.ui.design.PosterCardPlaceholder
import dev.naison.crossfin.ui.design.PosterSize
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.ease
import dev.naison.crossfin.ui.design.isPortrait
import dev.naison.crossfin.ui.design.islandRoom
import dev.naison.crossfin.ui.design.spec
import dev.naison.crossfin.ui.design.statusBar
import dev.naison.crossfin.ui.design.tabCrossing
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.touchMargin
import dev.naison.crossfin.ui.design.touchTop
import dev.naison.crossfin.ui.design.tsp
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.library_cant_load_more
import dev.naison.crossfin.ui.resources.library_jump_to
import dev.naison.crossfin.ui.resources.library_loading
import dev.naison.crossfin.ui.resources.toast_server_no_answer
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * A library on a phone or a tablet (boards TbLLibrary, TbPLibrary): the top bar with the tabs, a
 * grid of 8 posters a line (5 in portrait) that scrolls under a finger, and the letter rail at the
 * right, under the Settings button. The states that are not drawn follow the TV: grey posters while
 * loading (ShLoad1), the message of an empty library (LiEmpty), the full-screen error (ShErr1) and
 * the toast of a page that failed (LiNextErr). On a phone (PhLib2): 3 posters a line, no top bar;
 * the [Island] names the library and opens the others. The window "Sort and filter" and the message
 * of filters that match nothing are those of the TV; on a phone the window is a panel.
 */
@Composable
internal fun TouchLibrary(state: LibraryUiState, actions: LibraryActions) {
    val toast =
        ToastData(
            stringResource(Res.string.library_cant_load_more),
            stringResource(Res.string.toast_server_no_answer),
        )
    Box(Modifier.fillMaxSize()) {
        if (state.unreachable) {
            ServerError(actions::retry, actions::back)
        } else {
            // Another library: the old grid and the new one cross, as on the TV (AnTab). A new
            // library starts at its top.
            Crossfade(
                state,
                { it.libraryId },
                LocalMotion.current.tabCrossing(),
                Modifier.fillMaxSize(),
            ) { shown ->
                val portrait = isPortrait()
                val cards = shown.posters
                val name = shown.libraries.firstOrNull { it.id == shown.libraryId }?.name.orEmpty()
                when {
                    cards == null ->
                        TouchLoading(name, portrait, shown.view.sort == LibrarySort.Name)
                    shown.noMatch -> NoMatch(name, actions::resetFilters)
                    cards.isEmpty() -> Empty(name)
                    else -> TouchGrid(cards, shown, actions, portrait)
                }
            }
            if (LocalPhone.current)
                Island(
                    IslandTab.Libraries,
                    state.libraries,
                    onHome = actions::back,
                    onLibrary = actions::openLibrary,
                    onSearch = actions::openSearch,
                    libraryId = state.libraryId,
                    onFilter = actions::openSort,
                    filterCount = state.view.filterCount,
                )
            else
                TopBar(
                    onBack = actions::back,
                    tabs = state.libraries.map { it.name },
                    selectedTab =
                        state.libraries
                            .indexOfFirst { it.id == state.libraryId }
                            .takeIf { it >= 0 },
                    onTab = { actions.openLibrary(state.libraries[it]) },
                    onSearch = actions::openSearch,
                    onSettings = actions::openSettings,
                    onFilter = actions::openSort,
                    filterCount = state.view.filterCount,
                )
            SortWindows(state, actions)
        }
        EventToast(state.nextPageFailed.takeIf { it }, { toast }, actions::toastShown)
    }
}

/**
 * The grid and the letter rail. The rail marks the letter of the first title on screen, or the
 * letter picked last until a finger moves the grid: at the end of the library the grid cannot bring
 * the last letters to the top. A tap on a letter, or a finger dragged along the rail, brings the
 * line of the letter's first title to the top; meanwhile the titles of the other letters are dimmed
 * ([LetterVeil]). The pages load as the grid shows them, as on the TV; a tap on a grey poster asks
 * its page again, which is how a page that failed is retried. Without the sort by name there is no
 * rail, and the grid keeps its place.
 */
@Composable
private fun TouchGrid(
    posters: List<ItemCard?>,
    state: LibraryUiState,
    actions: LibraryActions,
    portrait: Boolean,
) {
    val letters = state.letters
    val columns = columns(portrait)
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    var jump by remember { mutableStateOf<Job?>(null) }
    var picked by remember { mutableStateOf<Char?>(null) }
    var underFinger by remember { mutableStateOf<Char?>(null) }
    val veil = rememberLetterVeil(underFinger.takeIf { letters != null })
    val marked by
        remember(letters) {
            derivedStateOf {
                underFinger ?: picked ?: letters?.letterAt(gridState.firstVisibleItemIndex)
            }
        }
    LaunchedEffect(gridState) {
        snapshotFlow {
            val items = gridState.layoutInfo.visibleItemsInfo
            (items.firstOrNull()?.index ?: 0) to (items.lastOrNull()?.index ?: 0)
        }
            .collect { (first, last) -> actions.show(first, last) }
    }
    TouchPosters(
        portrait,
        gridState,
        posters.size,
        // A finger on the grid: the rail follows the grid again.
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, PointerEventPass.Initial)
                picked = null
            }
        },
    ) { i ->
        val poster = posters[i]
        if (poster == null) {
            PosterCardPlaceholder(Modifier.tap(ripple = null) { actions.need(i) }, PosterSize.Grid)
        } else {
            PosterCard(
                poster.title,
                poster.image,
                poster.kind,
                { actions.open(poster) },
                Modifier.letterVeil(veil) { letters?.letterAt(i) },
                size = PosterSize.Grid,
                watched = poster.watched,
                remaining = poster.remaining,
            )
        }
    }
    if (state.view.sort == LibrarySort.Name)
        TouchRail(
            letters,
            usable = letters != null || state.lettersFailed,
            marked = { marked },
            portrait,
            onFinger = { underFinger = it },
        ) { letter ->
            jump?.cancel()
            jump = scope.launch {
                val index = actions.indexOfLetter(letter) ?: return@launch
                picked = letter
                gridState.scrollToItem(index / columns * columns)
            }
        }
}

/**
 * The grid of posters: from the screen's margin to the letter rail, the first line 24 dp under the
 * top bar. Once scrolled, the lines above do not show behind the top bar, as on the TV (board
 * LiScrolled).
 */
@Composable
private fun TouchPosters(
    portrait: Boolean,
    gridState: LazyGridState,
    count: Int,
    modifier: Modifier = Modifier,
    scrolls: Boolean = true,
    poster: @Composable (Int) -> Unit,
) {
    val phone = LocalPhone.current
    val margin = touchMargin(portrait)
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns(portrait)),
        modifier =
            modifier
                .fillMaxSize()
                .padding(
                    top = if (phone) statusBar() else touchTop(portrait) + 72.tdp - ROW_GAP,
                ),
        state = gridState,
        contentPadding =
            PaddingValues(
                start = margin,
                top = if (phone) PHONE_TOP else ROW_GAP,
                // The rail and the 2 dp left between it and the last column.
                end =
                    when {
                        phone -> PHONE_RAIL_END + PHONE_RAIL + 2.tdp
                        portrait -> margin + 45.tdp
                        else -> margin + 46.tdp
                    },
                bottom = if (phone) islandRoom() else touchBottom(portrait),
            ),
        horizontalArrangement = Arrangement.spacedBy(if (phone) 10.tdp else 14.tdp),
        verticalArrangement = Arrangement.spacedBy(if (phone) 14.tdp else ROW_GAP),
        userScrollEnabled = scrolls,
    ) {
        items(count, key = { it }) { poster(it) }
    }
}

/**
 * The letter rail of the tablet: "#" then A to Z, spread from 12 dp under the Settings button down
 * to the bottom margin, in line with that button. The [marked] letter has the selected outline. A
 * letter with no title is dimmed and cannot be picked. Not [usable] (rail loading): every letter is
 * dimmed. [letters] null but usable (rail failed): every letter can be picked. A tap picks the
 * letter under the finger; a finger dragged along the rail picks each letter it reaches, which a
 * bubble shows beside the finger (TbAnRailL, TbAnRailP). [onFinger]: the letter under the finger,
 * null once it leaves. On a phone the rail is at the screen's edge, down to the island (PhLib2).
 */
@Composable
private fun TouchRail(
    letters: Letters?,
    usable: Boolean,
    marked: () -> Char?,
    portrait: Boolean,
    onFinger: (Char?) -> Unit = {},
    onLetter: (Char) -> Unit,
) {
    val pick by rememberUpdatedState(onLetter)
    val hold by rememberUpdatedState(onFinger)
    val bubble = remember { Bubble() }
    val phone = LocalPhone.current
    val width = if (phone) PHONE_RAIL else 48.tdp
    Box(
        Modifier.fillMaxSize()
            .padding(
                top = if (phone) statusBar() + PHONE_TOP else touchTop(portrait) + 60.tdp,
                end = if (phone) PHONE_RAIL_END else touchMargin(portrait),
                bottom = if (phone) islandRoom() - 8.tdp else touchBottom(portrait),
            ),
        contentAlignment = Alignment.TopEnd,
    ) {
        LetterBubble(bubble, width)
        Column(
            Modifier.width(width).fillMaxHeight().pointerInput(letters, usable) {
                if (!usable) return@pointerInput
                awaitEachGesture {
                    var last: Char? = null
                    val at = { y: Float ->
                        bubble.y = y
                        val place = (y / size.height * LETTERS.size).toInt()
                        val letter = LETTERS[place.coerceIn(0, LETTERS.lastIndex)]
                        if (letter != last && letters?.isEmpty(letter) != true) {
                            last = letter
                            bubble.letter = letter
                            bubble.shown = true
                            hold(letter)
                            pick(letter)
                        }
                    }
                    try {
                        val down = awaitFirstDown()
                        down.consume()
                        at(down.position.y)
                        drag(down.id) {
                            it.consume()
                            at(it.position.y)
                        }
                    } finally {
                        bubble.shown = false
                        hold(null)
                    }
                }
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LETTERS.forEach { letter ->
                val enabled = usable && letters?.isEmpty(letter) != true
                val selected = letter == marked()
                val label = stringResource(Res.string.library_jump_to, letter.toString())
                Box(
                    Modifier.weight(1f).fillMaxWidth().semantics {
                        role = Role.Button
                        contentDescription = label
                        this.selected = selected
                        if (enabled)
                            onClick {
                                pick(letter)
                                true
                            }
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        (if (phone) Modifier.size(22.tdp) else Modifier.size(24.tdp, 25.tdp)).then(
                            if (selected) Modifier.border(2.tdp, Colors.Selected, Corners.Full)
                            else Modifier,
                        ),
                        contentAlignment = Alignment.Center,
                    ) {
                        val color =
                            when {
                                selected -> Colors.Text
                                enabled -> Colors.TextSecondary
                                else -> Colors.LetterEmpty
                            }
                        BasicText(
                            letter.toString(),
                            style =
                                Type.Letter.copy(color, fontSize = if (phone) 11.tsp else 12.tsp),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** What the bubble of the letter rail shows: [letter], beside the finger at [y] px of the rail. */
@Stable
private class Bubble {
    var letter by mutableStateOf<Char?>(null)
    var y by mutableFloatStateOf(0f)
    var shown by mutableStateOf(false)
}

/**
 * The bubble, 20 dp left of the rail, [rail] wide: it fades in under the finger and out when it
 * leaves.
 */
@Composable
private fun LetterBubble(bubble: Bubble, rail: Dp) {
    val millis = if (bubble.shown) AnRail.IN else AnRail.OUT
    val opacity by
        animateFloatAsState(
            if (bubble.shown) 1f else 0f,
            LocalMotion.current.spec(ease(millis), ease(millis)),
        )
    val letter = bubble.letter ?: return
    Box(
        Modifier.graphicsLayer {
                translationX = -(rail + 20.tdp).toPx()
                translationY = bubble.y - size.height / 2
                alpha = opacity
            }
            .size(64.tdp)
            .dropShadow(
                CircleShape,
                Shadow(
                    radius = 16.tdp,
                    color = Colors.BubbleShadow,
                    offset = DpOffset(0.tdp, 4.tdp),
                ),
            )
            .background(Colors.Text, CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            letter.toString(),
            style = Type.FormTitle.copy(Color.Black, fontSize = 32.tsp),
            maxLines = 1,
        )
    }
}

/**
 * A library that loads, as board ShLoad1 on the TV: one screen of grey posters and the dimmed
 * letters of the rail, when the library is [byName].
 */
@Composable
private fun TouchLoading(name: String, portrait: Boolean, byName: Boolean) {
    val label = stringResource(Res.string.library_loading, name)
    TouchPosters(
        portrait,
        rememberLazyGridState(),
        columns(portrait) * if (portrait) 5 else 3,
        Modifier.semantics { contentDescription = label },
        scrolls = false,
    ) {
        PosterCardPlaceholder(size = PosterSize.Grid)
    }
    if (byName) TouchRail(null, usable = false, marked = { null }, portrait) {}
}

/** Bottom margin of a tablet library: 24 dp, 28 dp in portrait, above the navigation bar. */
@Composable
private fun touchBottom(portrait: Boolean): Dp =
    WindowInsets.safeDrawing
        .asPaddingValues()
        .calculateBottomPadding()
        .coerceAtLeast(if (portrait) 28.tdp else 24.tdp)

/** Posters a line: 8 in landscape, 5 in portrait (tablet rules); 3 on a phone (PhLib2). */
@Composable
private fun columns(portrait: Boolean) =
    when {
        LocalPhone.current -> 3
        portrait -> 5
        else -> 8
    }

/** On a phone: the first line under the status bar, the rail and its space to the edge (PhLib2). */
private val PHONE_TOP = 12.tdp
private val PHONE_RAIL = 32.tdp
private val PHONE_RAIL_END = 2.tdp

private val ROW_GAP = 16.tdp
