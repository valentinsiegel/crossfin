package dev.naison.crossfin.ui.library

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.FocusRoom
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.Letter
import dev.naison.crossfin.ui.design.PosterCard
import dev.naison.crossfin.ui.design.PosterCardPlaceholder
import dev.naison.crossfin.ui.design.PosterSize
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.TimeFormat
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.ToastHost
import dev.naison.crossfin.ui.design.ToastState
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.library_cant_load_more
import dev.naison.crossfin.ui.resources.library_empty_text
import dev.naison.crossfin.ui.resources.library_empty_title
import dev.naison.crossfin.ui.resources.library_jump_to
import dev.naison.crossfin.ui.resources.library_loading
import dev.naison.crossfin.ui.resources.toast_server_no_answer
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * A library (boards LibraryFilms, Library, ShLoad1, ShTabs1, LiScrolled, LiLetter, LiEmpty,
 * ShFocusBack, LiNextErr). The screen opens with the focus on its tab, as after OK on a tab.
 */
@Composable
fun LibraryScreen(state: LibraryUiState, actions: LibraryActions, focus: FocusMemory = rememberFocusMemory(tabKey(state.libraryId))) {
    val toasts = remember { ToastState() }
    val toastTitle = stringResource(Res.string.library_cant_load_more)
    val toastText = stringResource(Res.string.toast_server_no_answer)
    LaunchedEffect(state.nextPageFailed) {
        if (!state.nextPageFailed) return@LaunchedEffect
        toasts.show(ToastData(toastTitle, toastText))
        actions.toastShown()
    }
    val name = state.libraries.firstOrNull { it.id == state.libraryId }?.name.orEmpty()
    val tab = focus.requester(tabKey(state.libraryId))
    // The poster that had the focus last, or after a jump the letter's first title: Right from the
    // rail and Down from the top bar go there. A new library starts at its first title.
    val poster = rememberSaveable(state.libraryId) { mutableIntStateOf(0) }
    val down = Modifier.focusProperties { if (state.grid?.posters?.isNotEmpty() == true) down = focus.requester(posterKey(poster.intValue)) }
    Box(Modifier.fillMaxSize()) {
        val grid = state.grid
        if (state.unreachable) {
            ServerError(actions::retry, actions::back)
        } else {
            when {
                grid == null -> Loading(name)
                grid.posters.isEmpty() -> Empty(name)
                // A new library starts at its top, with its first title remembered.
                else -> key(state.libraryId) { Grid(grid, actions, focus, tab, poster) }
            }
            TopBar(
                TimeFormat.System,
                onBack = actions::back,
                tabs = state.libraries.map { it.name },
                selectedTab = state.libraries.indexOfFirst { it.id == state.libraryId }.takeIf { it >= 0 },
                onTab = { actions.openLibrary(state.libraries[it]) },
                tabModifier = { down.focusMemory(focus, tabKey(state.libraries[it].id)) },
                onSearch = actions::openSearch,
                onSettings = actions::openSettings,
                searchModifier = down.focusMemory(focus, SEARCH),
                settingsModifier = down.focusMemory(focus, SETTINGS),
            )
        }
        ToastHost(toasts)
    }
    // On opening, and coming back with Back: the element that had the focus, else the tab. The
    // tabs come with the first load.
    LaunchedEffect(state.unreachable, state.libraries.isEmpty()) {
        if (!state.unreachable && !focus.focus()) focus.focus(tabKey(state.libraryId))
    }
}

/**
 * The letter rail and the grid. Left from the first column goes to the letter of the focused
 * poster; Right from the rail to that poster, or after a jump to the letter's first title; Up from
 * the first row to the library's tab. OK on a letter moves the grid to its first title; the focus
 * stays on the letter.
 */
@Composable
private fun Grid(grid: LibraryGrid, actions: LibraryActions, focus: FocusMemory, tab: FocusRequester, focused: MutableIntState) {
    val gridState = rememberLazyGridState()
    var poster by focused
    // The row shown first under the top bar; the grid moves by whole rows (boards LibraryFilms, LiScrolled).
    var topRow by rememberSaveable { mutableIntStateOf(0) }
    val marked = grid.letters.letterAt(poster)
    val letters = remember { LETTERS.associateWith { FocusRequester() } }
    val scope = rememberCoroutineScope()
    Column(
        Modifier.padding(start = 96.bp, top = 134.bp).width(48.bp)
            .focusProperties {
                onEnter = { if (requestedFocusDirection != FocusDirection.Enter) letters.getValue(marked).requestFocus() }
            }
            .focusGroup(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LETTERS.forEach { letter ->
            Letter(
                letter.toString(),
                stringResource(Res.string.library_jump_to, letter.toString()),
                selected = letter == marked,
                enabled = !grid.letters.isEmpty(letter),
                onClick = {
                    val index = grid.letters.indexOf(letter)
                    poster = index
                    topRow = index / COLUMNS
                    scope.launch { gridState.scrollToItem(topRow * COLUMNS) }
                },
                modifier = Modifier.focusRequester(letters.getValue(letter)).focusProperties { right = focus.requester(posterKey(poster)) },
            )
        }
    }
    val visible = {
        val items = gridState.layoutInfo.visibleItemsInfo
        (items.firstOrNull()?.index ?: 0) to (items.lastOrNull()?.index ?: 0)
    }
    LaunchedEffect(gridState) {
        snapshotFlow(visible).collect { (first, last) -> actions.show(first, last) }
    }
    // A focused poster in a row above the grid brings that row to the top; in a row cut at the
    // bottom, it moves the grid up by as many rows as needed to show it whole. No animation.
    val scrollTo = { index: Int ->
        val info = gridState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull()
        if (item != null) {
            val pitch = item.size.height + info.mainAxisItemSpacing
            val shown = (info.viewportSize.height - info.beforeContentPadding - item.size.height) / pitch + 1
            val row = index / COLUMNS
            val top = when {
                row < topRow -> row
                row >= topRow + shown -> row - shown + 1
                else -> topRow
            }
            if (top != topRow) {
                topRow = top
                scope.launch { gridState.scrollToItem(top * COLUMNS) }
            }
        }
    }
    Box(
        Modifier
            .padding(start = GRID_LEFT, top = 134.bp - GRID_TOP_ROOM)
            .focusProperties {
                onExit = {
                    when (requestedFocusDirection) {
                        FocusDirection.Up -> tab.requestFocus()
                        FocusDirection.Left -> letters.getValue(marked).requestFocus()
                        else -> Unit
                    }
                }
            }
            .focusGroup()
            // A key in the grid asks again for a page that failed, whether the focus moves or not.
            .onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyDown) visible().let { (first, last) -> actions.show(first, last) }
                false
            }
    ) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides NoScrollToFocus) {
            // Not PosterGrid: its focus restorer would send Right from the rail back to the last
            // focused poster instead of the first title of the letter just jumped to.
            LazyVerticalGrid(
                columns = GridCells.Fixed(COLUMNS),
                state = gridState,
                contentPadding = PaddingValues(start = 180.bp - GRID_LEFT, top = GRID_TOP_ROOM, end = 96.bp, bottom = FocusRoom),
                horizontalArrangement = Arrangement.spacedBy(20.bp),
                verticalArrangement = Arrangement.spacedBy(ROW_GAP),
            ) {
                items(grid.posters.size, key = { it }) { i ->
                val p = grid.posters[i]
                if (p == null) {
                    PosterCardPlaceholder(size = PosterSize.Grid)
                } else {
                    PosterCard(
                        p.title,
                        p.image,
                        p.kind,
                        { actions.open(p) },
                        Modifier.focusMemory(focus, posterKey(i)).onFocusChanged {
                            if (it.hasFocus) {
                                poster = i
                                scrollTo(i)
                            }
                        },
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

/** Board ShLoad1: dimmed letters and grey posters. Only the top bar can take the focus. */
@Composable
private fun Loading(name: String) {
    Column(Modifier.padding(start = 96.bp, top = 134.bp).width(48.bp), horizontalAlignment = Alignment.CenterHorizontally) {
        LETTERS.forEach { Letter(it.toString(), it.toString(), selected = false, enabled = false, onClick = {}) }
    }
    val label = stringResource(Res.string.library_loading, name)
    Column(
        Modifier.padding(start = 180.bp, top = 134.bp).semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(ROW_GAP),
    ) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) { repeat(8) { PosterCardPlaceholder(size = PosterSize.Grid) } }
        }
    }
}

/** Board LiEmpty: no rail, no grid; the focus stays on the tab. */
@Composable
private fun Empty(name: String) {
    Column(
        Modifier.fillMaxSize().padding(top = 134.bp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.EmptyLibrary, 96.bp, Colors.TextSecondary)
        BasicText(stringResource(Res.string.library_empty_title, name), Modifier.padding(top = 28.bp), style = Type.ErrorTitle)
        BasicText(
            stringResource(Res.string.library_empty_text),
            Modifier.padding(top = 14.bp),
            style = Type.Body.copy(color = Colors.TextSecondary, textAlign = TextAlign.Center),
        )
    }
}

/** The grid scrolls only by [Grid]'s own rule, not to bring the focused poster into view. */
private val NoScrollToFocus = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = 0f
}

private fun tabKey(libraryId: String) = "tab:$libraryId"

private fun posterKey(index: Int) = "poster:$index"

private const val SEARCH = "search"
private const val SETTINGS = "settings"

/** The grid starts left of its first column, so that the focus glow of that column is not cut. */
private val GRID_LEFT = 150.bp
private val ROW_GAP = 26.bp

/**
 * Room above the first row for its focus ring; the glow above it is cut. The grid stays below the
 * top bar, so that the row above, once scrolled, is neither seen behind the top bar (board
 * LiScrolled) nor reached from it with Left or Right.
 */
private val GRID_TOP_ROOM = 20.bp

/** Columns of the grid: 8 posters of 188 px fit between the rail and the right margin. */
private const val COLUMNS = 8
