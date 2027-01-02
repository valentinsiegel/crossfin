package dev.naison.crossfin.ui.library

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.naison.crossfin.core.LibrarySort
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.design.AnDown
import dev.naison.crossfin.ui.design.AnLoad
import dev.naison.crossfin.ui.design.Arrival
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.Crossfade
import dev.naison.crossfin.ui.design.EventToast
import dev.naison.crossfin.ui.design.FocusRoom
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LeaveAfter
import dev.naison.crossfin.ui.design.Letter
import dev.naison.crossfin.ui.design.Loadable
import dev.naison.crossfin.ui.design.LocalKeys
import dev.naison.crossfin.ui.design.LocalLoadingBand
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.Message
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.NoScrollToFocus
import dev.naison.crossfin.ui.design.PosterCard
import dev.naison.crossfin.ui.design.PosterCardPlaceholder
import dev.naison.crossfin.ui.design.PosterSize
import dev.naison.crossfin.ui.design.ScreenMargin
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.arrive
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.ease
import dev.naison.crossfin.ui.design.isRepeat
import dev.naison.crossfin.ui.design.rememberArrival
import dev.naison.crossfin.ui.design.tabCrossing
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.library_cant_load_more
import dev.naison.crossfin.ui.resources.library_empty_text
import dev.naison.crossfin.ui.resources.library_empty_title
import dev.naison.crossfin.ui.resources.library_jump_to
import dev.naison.crossfin.ui.resources.library_loading
import dev.naison.crossfin.ui.resources.library_no_match_text
import dev.naison.crossfin.ui.resources.library_no_match_title
import dev.naison.crossfin.ui.resources.library_reset_filters
import dev.naison.crossfin.ui.resources.toast_server_no_answer
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * A library (boards LibraryFilms, Library, ShLoad1, ShTabs1, LiScrolled, LiLetter, LiEmpty,
 * ShFocusBack, LiNextErr, LiSortBtn, LiSortNone). The screen opens with the focus on its tab, as
 * after OK on a tab. On a phone or a tablet: [TouchLibrary].
 */
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    actions: LibraryActions,
    focus: FocusMemory = rememberFocusMemory(),
) {
    if (LocalTouch.current) return TouchLibrary(state, actions)
    val toast =
        ToastData(
            stringResource(Res.string.library_cant_load_more),
            stringResource(Res.string.toast_server_no_answer),
        )
    val tab = focus.requester(tabKey(state.libraryId))
    // The poster that had the focus last, or after a jump the letter's first title: Right from the
    // rail and Down from the top bar go there. A new library, and another sort or filter, starts at
    // its first title.
    val poster = rememberSaveable(state.libraryId, state.view) { mutableIntStateOf(0) }
    val posters = state.posters
    // Read when the focus moves, not when the top bar was last composed.
    val current by rememberUpdatedState(posters)
    val down = Modifier.focusProperties {
        if (current?.getOrNull(poster.intValue) != null)
            down = focus.requester(posterKey(poster.intValue))
    }
    val arrival = rememberArrival(posters != null)
    Box(Modifier.fillMaxSize()) {
        if (state.unreachable) {
            ServerError(actions::retry, actions::back)
        } else {
            // Another library: the old grid and the new one cross (AnTab). A new library starts at
            // its top.
            // The grid going away keeps its own focused poster.
            Crossfade(
                state to poster,
                { it.first.libraryId },
                LocalMotion.current.tabCrossing(),
                Modifier.fillMaxSize(),
            ) { (shown, focused) ->
                val cards = shown.posters
                val shownName =
                    shown.libraries.firstOrNull { it.id == shown.libraryId }?.name.orEmpty()
                if (cards?.isEmpty() == true) {
                    if (shown.noMatch)
                        NoMatch(
                            shownName,
                            actions::resetFilters,
                            Modifier.focusMemory(focus, RESET),
                        )
                    else Empty(shownName)
                } else {
                    Loadable(
                        arrival,
                        cards != null,
                        Modifier.fillMaxSize(),
                        placeholder = { LoadingPosters(shownName) },
                    ) {
                        if (cards != null)
                            Grid(
                                cards,
                                shown.letters,
                                shown.lettersFailed,
                                shown.view.sort == LibrarySort.Name,
                                actions,
                                focus,
                                tab,
                                focused,
                                arrival,
                            )
                    }
                    if (cards == null && shown.view.sort == LibrarySort.Name)
                        Rail(
                            null,
                            usable = false,
                            marked = { null },
                            rail = emptyMap(),
                            onLetter = {},
                            right = { FocusRequester.Default },
                        )
                }
            }
            TopBar(
                onBack = actions::back,
                tabs = state.libraries.map { it.name },
                selectedTab =
                    state.libraries.indexOfFirst { it.id == state.libraryId }.takeIf { it >= 0 },
                onTab = { actions.openLibrary(state.libraries[it]) },
                tabModifier = { down.focusMemory(focus, tabKey(state.libraries[it].id)) },
                onSearch = actions::openSearch,
                onSettings = actions::openSettings,
                searchModifier = down.focusMemory(focus, SEARCH),
                settingsModifier = down.focusMemory(focus, SETTINGS),
                onFilter = actions::openSort,
                filterCount = state.view.filterCount,
                filterModifier = down.focusMemory(focus, FILTER),
            )
            SortWindows(state, actions)
        }
        EventToast(state.nextPageFailed.takeIf { it }, { toast }, actions::toastShown)
    }
    // On opening, and coming back with Back: the element that had the focus, else the tab.
    // Also when the last title was removed on the server. The window "Sort and filter" keeps the
    // focus; closed, it gives it back to its button, or to the one that resets the filters when
    // nothing matches them.
    val window = state.sortPage != null
    val opened = remember { booleanArrayOf(false) }
    LaunchedEffect(state.unreachable, posters?.isEmpty() == true, window) {
        if (window) opened[0] = true
        if (window || state.unreachable) return@LaunchedEffect
        val closed = opened[0]
        opened[0] = false
        if (state.noMatch && focus.focus(RESET)) return@LaunchedEffect
        if (closed && focus.focus(FILTER)) return@LaunchedEffect
        if (!focus.focus()) focus.focus(tabKey(state.libraryId))
    }
}

/**
 * The letter rail, when the library is [byName], and the grid. Left from the first column goes to
 * the letter of the focused poster; Right from the rail to that poster, or after a jump to the
 * letter's first title; Up from the first row to the library's tab. The focus moving to another
 * letter of the rail (once Up or Down is released), or OK on a letter, moves the grid: the line
 * holding the letter's first title comes first under the top bar (HandNew13, board LiLetter); the
 * focus stays on the letter. While it is on the rail, the titles of the other letters are dimmed
 * ([LetterVeil]).
 *
 * Back from the grid once scrolled, or from the rail then, goes to the library's tab; the grid
 * stays where it is (owner's rule).
 *
 * Up and Down are handled here, by whole rows: the focus moves only to a loaded poster. Toward a
 * row still loading it stays where it is, and the first press (not the repeats of a held key) asks
 * for that row's page again if it failed.
 */
@Composable
private fun Grid(
    posters: List<ItemCard?>,
    letters: Letters?,
    lettersFailed: Boolean,
    byName: Boolean,
    actions: LibraryActions,
    focus: FocusMemory,
    tab: FocusRequester,
    focused: MutableIntState,
    arrival: Arrival,
) {
    val gridState = rememberLazyGridState()
    var poster by focused
    // The row shown first under the top bar (boards LibraryFilms, LiScrolled).
    var topRow by rememberSaveable { mutableIntStateOf(0) }
    // Read in a derived state, so that a focus move recomposes only the marked letters.
    val marked by remember(letters) { derivedStateOf { letters?.letterAt(focused.intValue) } }
    var onRail by remember { mutableStateOf(false) }
    var inGrid by remember { mutableStateOf(false) }
    val backToTab by remember { derivedStateOf { topRow > 0 && (inGrid || onRail) } }
    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = backToTab,
        onBackCompleted = { tab.requestFocus() },
    )
    val veil = rememberLetterVeil(marked.takeIf { onRail && letters != null })
    val scope = rememberCoroutineScope()
    var jump by remember { mutableStateOf<Job?>(null) }
    val rail = remember { LETTERS.associateWith { FocusRequester() } }
    // Rows above this one are drawn as placeholders: they cannot take the focus from the top bar.
    // While the grid slides they keep their posters.
    var blocked by rememberSaveable { mutableIntStateOf(topRow) }
    // Slides running: a cut slide ends after the one that cut it has started.
    var slides by remember { mutableIntStateOf(0) }
    // Puts [row] first under the top bar: it slides there when [animated] (AnDown), else jumps. At
    // the end of the library the grid cannot go that far: the first row shown, even in part, is
    // then the one to compose as posters, and the first row shown whole is the top row, so that a
    // focus moving to the row cut above it scrolls the grid.
    val showRow: suspend (Int, Boolean) -> Unit = { row, animated ->
        topRow = row
        blocked = minOf(blocked, row)
        val info = gridState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull()
        if (animated && item != null) {
            val pitch = item.size.height + info.mainAxisItemSpacing
            val now =
                gridState.firstVisibleItemIndex / COLUMNS * pitch +
                    gridState.firstVisibleItemScrollOffset
            slides++
            try {
                gridState.animateScrollBy((row * pitch - now).toFloat(), ease(AnDown.NORMAL))
            } finally {
                slides--
            }
        } else {
            gridState.scrollToItem(row * COLUMNS)
        }
        val items = gridState.layoutInfo.visibleItemsInfo
        items.firstOrNull { it.offset.y >= 0 }?.let { topRow = it.row }
        blocked = items.firstOrNull { it.offset.y + it.size.height > 0 }?.row ?: topRow
    }
    // Titles removed on the server: the grid may have moved up, and the focused place may be gone.
    val count = remember { intArrayOf(posters.size) }
    val keyBefore = remember(posters.size) { focus.key }
    LaunchedEffect(posters.size) {
        val removed = posters.size < count[0]
        count[0] = posters.size
        if (!removed) return@LaunchedEffect
        val gone = poster > posters.lastIndex
        val focusedHere = keyBefore == posterKey(poster)
        if (gone) poster = posters.lastIndex
        withFrameNanos {}
        showRow(minOf(topRow, posters.lastIndex / COLUMNS), false)
        if (gone && focusedHere) focus.focus(posterKey(poster))
    }
    val motion = LocalMotion.current
    val keys = LocalKeys.current
    // A poster in a row above the grid brings that row to the top; in a row cut at the bottom, it
    // moves the grid up by as many rows as needed to show it whole.
    val scrollTo = { index: Int ->
        val info = gridState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull()
        if (item != null) {
            val pitch = item.size.height + info.mainAxisItemSpacing
            val shown =
                (info.viewportSize.height - info.beforeContentPadding - item.size.height) / pitch +
                    1
            val row = index / COLUMNS
            val top =
                when {
                    row < topRow -> row
                    row >= topRow + shown -> row - shown + 1
                    else -> topRow
                }
            if (top != topRow) {
                topRow = top
                val animated = motion == Motion.Normal && keys.arrowMove()
                scope.launch { showRow(top, animated) }
            }
        }
    }
    if (byName)
        Rail(
            letters,
            usable = letters != null || lettersFailed,
            marked = { marked },
            rail = rail,
            onLetter = { letter ->
                jump?.cancel()
                jump = scope.launch {
                    val index = actions.indexOfLetter(letter) ?: return@launch
                    poster = index
                    showRow(index / COLUMNS, false)
                }
            },
            // A poster still loading cannot take the focus: Right then does nothing.
            right = {
                if (posters.getOrNull(poster) != null) focus.requester(posterKey(poster))
                else FocusRequester.Cancel
            },
            modifier = Modifier.onFocusChanged { onRail = it.hasFocus },
        )
    val visible = {
        val items = gridState.layoutInfo.visibleItemsInfo
        (items.firstOrNull()?.index ?: 0) to (items.lastOrNull()?.index ?: 0)
    }
    LaunchedEffect(gridState) {
        snapshotFlow(visible).collect { (first, last) -> actions.show(first, last) }
    }
    Box(
        Modifier.padding(start = GRID_LEFT, top = 134.bp - FocusRoom)
            .focusProperties {
                onExit = {
                    when (requestedFocusDirection) {
                        FocusDirection.Up -> tab.requestFocus()
                        FocusDirection.Left ->
                            if (byName) marked?.let { rail.getValue(it).requestFocus() }
                            else cancelFocusChange()
                        else -> Unit
                    }
                }
            }
            .onFocusChanged { inGrid = it.hasFocus }
            .focusGroup()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val step =
                    when (event.key) {
                        Key.DirectionDown -> COLUMNS
                        Key.DirectionUp -> -COLUMNS
                        else -> return@onPreviewKeyEvent false
                    }
                var target = poster + step
                if (target < 0) return@onPreviewKeyEvent false // Up from the first row: the tab
                if (target >= posters.size) {
                    // Down to a last row shorter than this one: its last poster.
                    if (poster / COLUMNS == (posters.size - 1) / COLUMNS)
                        return@onPreviewKeyEvent true
                    target = posters.size - 1
                }
                if (posters[target] == null) {
                    if (!event.isRepeat()) actions.need(target)
                    return@onPreviewKeyEvent true
                }
                scrollTo(target)
                scope.launch {
                    withFrameNanos {}
                    focus.requester(posterKey(target)).requestFocus()
                }
                true
            }
            .drawWithContent {
                // Once scrolled, the row above does not show behind the top bar (board LiScrolled);
                // the glow of the first row shown still does.
                if (topRow == 0 && slides == 0) drawContent()
                else
                    clipRect(top = (FocusRoom - ROW_GAP).toPx()) {
                        this@drawWithContent.drawContent()
                    }
            },
    ) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides NoScrollToFocus) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(COLUMNS),
                state = gridState,
                contentPadding =
                    PaddingValues(
                        start = 180.bp - GRID_LEFT,
                        top = FocusRoom,
                        end = ScreenMargin,
                        bottom = FocusRoom,
                    ),
                horizontalArrangement = Arrangement.spacedBy(20.bp),
                verticalArrangement = Arrangement.spacedBy(ROW_GAP),
            ) {
                items(posters.size, key = { it }, contentType = { posters[it] != null }) { i ->
                    val p = posters[i]
                    // A row above the grid, hidden under the top bar, cannot take the focus from
                    // it.
                    // Read in a derived state, so that a new top row recomposes only the rows
                    // that change.
                    val hidden by remember(i) { derivedStateOf { i / COLUMNS < blocked } }
                    if (p == null || hidden) {
                        // Hidden, it is drawn but not seen: without the loading band, which would
                        // run for it.
                        key(hidden) {
                            CompositionLocalProvider(
                                LocalLoadingBand provides
                                    LocalLoadingBand.current.takeUnless { hidden },
                            ) {
                                PosterCardPlaceholder(size = PosterSize.Grid)
                            }
                        }
                    } else {
                        PosterCard(
                            p.title,
                            p.image,
                            p.kind,
                            { actions.open(p) },
                            Modifier.arrive(arrival, AnLoad.cardDelay(i % COLUMNS))
                                .focusMemory(focus, posterKey(i))
                                .onFocusChanged {
                                    if (it.hasFocus) {
                                        poster = i
                                        scrollTo(i)
                                    }
                                }
                                .letterVeil(veil) { letters?.letterAt(i) },
                            size = PosterSize.Grid,
                            watched = p.watched,
                            remaining = p.remaining,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The letter rail. Not [usable] (rail loading): every letter dimmed, none can take the focus.
 * [letters] null but usable (rail failed): every letter can be pressed. Entering the rail from the
 * grid goes to the [marked] letter.
 */
@Composable
private fun Rail(
    letters: Letters?,
    usable: Boolean,
    marked: () -> Char?,
    rail: Map<Char, FocusRequester>,
    onLetter: (Char) -> Unit,
    right: () -> FocusRequester,
    modifier: Modifier = Modifier,
) {
    val focused = remember { arrayOfNulls<Char>(1) }
    Column(
        modifier
            .padding(start = ScreenMargin, top = 134.bp)
            .width(48.bp)
            .focusProperties {
                onEnter = {
                    val letter = marked()
                    if (requestedFocusDirection != FocusDirection.Enter && letter != null)
                        rail.getValue(letter).requestFocus()
                }
            }
            .focusGroup()
            // The grid follows the focus when Up or Down is released: a held key moves along the
            // rail and costs one jump. Entering the rail from the grid lands on the marked letter:
            // the grid stays. Without the rail's starts (they failed), only OK asks the server.
            .onKeyEvent { event ->
                val letter = focused[0]
                if (
                    event.type == KeyEventType.KeyUp &&
                        event.key in VERTICAL &&
                        letters != null &&
                        letter != null &&
                        letter != marked()
                )
                    onLetter(letter)
                false
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LETTERS.forEach { letter ->
            Letter(
                letter.toString(),
                stringResource(Res.string.library_jump_to, letter.toString()),
                selected = letter == marked(),
                enabled = usable && letters?.isEmpty(letter) != true,
                onClick = { onLetter(letter) },
                modifier =
                    if (usable) {
                        Modifier.focusRequester(rail.getValue(letter))
                            .focusProperties { this.right = right() }
                            .onFocusChanged {
                                if (it.isFocused) focused[0] = letter
                                else if (focused[0] == letter) focused[0] = null
                            }
                    } else {
                        Modifier
                    },
            )
        }
    }
}

/**
 * Board ShLoad1: grey posters, with the dimmed letters of the rail. Only the top bar can take the
 * focus.
 */
@Composable
private fun LoadingPosters(name: String) {
    val label = stringResource(Res.string.library_loading, name)
    Column(
        Modifier.padding(start = 180.bp, top = 134.bp).semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(ROW_GAP),
    ) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) {
                repeat(COLUMNS) {
                    LeaveAfter(AnLoad.cardDelay(it)) {
                        PosterCardPlaceholder(size = PosterSize.Grid)
                    }
                }
            }
        }
    }
}

/** Board LiEmpty: no rail, no grid; the focus stays on the tab. */
@Composable
internal fun Empty(name: String) {
    Message(
        Icons.EmptyLibrary,
        stringResource(Res.string.library_empty_title, name),
        stringResource(Res.string.library_empty_text),
        Modifier.fillMaxSize().padding(top = if (LocalPhone.current) 0.bp else 134.bp),
    )
}

/** Board LiSortNone: the filters let no title through. [modifier] is for its button. */
@Composable
internal fun NoMatch(name: String, onReset: () -> Unit, modifier: Modifier = Modifier) {
    Message(
        Icons.NoResults,
        stringResource(Res.string.library_no_match_title),
        stringResource(Res.string.library_no_match_text, name),
        Modifier.fillMaxSize().padding(top = if (LocalPhone.current) 0.bp else 134.bp),
    ) {
        Box(Modifier.padding(top = 44.bp)) {
            Button(stringResource(Res.string.library_reset_filters), onReset, modifier)
        }
    }
}

private val VERTICAL = setOf(Key.DirectionUp, Key.DirectionDown)

private fun tabKey(libraryId: String) = "tab:$libraryId"

private fun posterKey(index: Int) = "poster:$index"

private const val SEARCH = "search"
private const val SETTINGS = "settings"
private const val FILTER = "filter"
private const val RESET = "reset"

/** The grid starts left of its first column, so that the focus glow of that column is not cut. */
private val GRID_LEFT = 120.bp
private val ROW_GAP = 26.bp

/** Columns of the grid: 8 posters of 188 px fit between the rail and the right margin. */
private const val COLUMNS = 8
