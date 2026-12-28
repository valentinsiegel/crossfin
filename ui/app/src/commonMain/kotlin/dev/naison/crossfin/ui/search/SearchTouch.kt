package dev.naison.crossfin.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.EpisodeCardPlaceholder
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.Island
import dev.naison.crossfin.ui.design.IslandIcon
import dev.naison.crossfin.ui.design.IslandTab
import dev.naison.crossfin.ui.design.KeyboardClosedEffect
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.PosterCardPlaceholder
import dev.naison.crossfin.ui.design.PosterSize
import dev.naison.crossfin.ui.design.Ripple
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.TitledRowPlaceholder
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.islandRoom
import dev.naison.crossfin.ui.design.islandSurface
import dev.naison.crossfin.ui.design.sized
import dev.naison.crossfin.ui.design.statusBar
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.touchField
import dev.naison.crossfin.ui.design.touchMargin
import dev.naison.crossfin.ui.design.touchTop
import dev.naison.crossfin.ui.design.tsp
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.back
import dev.naison.crossfin.ui.resources.nav_home
import dev.naison.crossfin.ui.resources.search
import dev.naison.crossfin.ui.resources.search_clear
import dev.naison.crossfin.ui.resources.search_searching
import org.jetbrains.compose.resources.stringResource

/**
 * Search on a phone or a tablet (boards TbLSearch, TbPSearch, TbLSearchIdle, TbPSearchIdle): Back
 * and the text field at the top, the rows of results over the whole width under them. The field is
 * typed with the system keyboard, which opens with the screen when nothing is typed yet and closes
 * when the results are scrolled. The states that are not drawn follow the TV, in the place of the
 * results: the hint before typing (SearchEmptyHint), grey rows while searching (SeLoad), "No
 * results" (SearchNoneMsg), the message of a failure (SeErr) and the full-screen error (ShErr1).
 */
@Composable
internal fun TouchSearch(state: SearchUiState, actions: SearchActions) {
    if (state.unreachable) return ServerError(actions::retry, actions::back)
    if (LocalPhone.current) return PhoneSearch(state, actions)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val portrait = maxHeight > maxWidth
        val margin = touchMargin(portrait)
        val top = touchTop(portrait)
        val field = remember { FocusRequester() }
        val focus = rememberFocusMemory()
        // What the results leave free: the keyboard and the bars of the system.
        val bottom =
            WindowInsets.ime
                .union(WindowInsets.safeDrawing)
                .asPaddingValues()
                .calculateBottomPadding()
        val rows = state.rows
        val place = Modifier.fillMaxSize().padding(top = top + 48.tdp, bottom = bottom)
        when {
            state.query.isBlank() -> Hint(place)
            rows == null ->
                TouchSearching(Modifier.padding(start = margin, top = top + RESULTS_TOP))
            state.failed -> Failed(place)
            rows.isEmpty() -> NoResults(state.query.trim(), place.padding(horizontal = margin))
            else -> {
                LazyColumn(
                    // Once scrolled, the rows do not show behind the field.
                    Modifier.fillMaxSize()
                        .padding(top = top + 48.tdp + RESULTS_CLIP)
                        .nestedScroll(rememberCloseKeyboard()),
                    contentPadding =
                        PaddingValues(
                            top = RESULTS_TOP - 48.tdp - RESULTS_CLIP,
                            bottom = bottom + 24.tdp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(28.tdp),
                ) {
                    items(rows, { it.kind }) { row -> ResultsRow(row, actions, focus, Modifier) }
                }
            }
        }
        TopBar(onBack = actions::back)
        // In the centre; on a phone, where it does not fit, from Back to the margin.
        val centred = (maxWidth - FIELD_WIDTH) / 2
        val afterBack = margin + 64.tdp
        val fits = centred >= afterBack
        TouchQueryField(
            state.query,
            actions::write,
            field,
            Modifier.padding(start = if (fits) centred else afterBack, top = top)
                .width(if (fits) FIELD_WIDTH else maxWidth - margin - afterBack),
        )
        // Coming back from a result, the keyboard stays closed: the results show.
        LaunchedEffect(Unit) { if (state.query.isEmpty()) field.requestFocus() }
    }
}

/**
 * Search on a phone (PhSearch2, PhSearch2Idle): the results start under the status bar. While the
 * text is typed the island is the field, over the keyboard, with Home beside it; once the keyboard
 * is closed the island is back and its Search part shows the words typed, a tap on which opens the
 * field again. Opened with nothing typed yet, the field and its keyboard show at once.
 */
@Composable
private fun PhoneSearch(state: SearchUiState, actions: SearchActions) {
    var typing by rememberSaveable { mutableStateOf(state.query.isEmpty()) }
    Box(Modifier.fillMaxSize()) {
        val margin = touchMargin(portrait = true)
        val top = statusBar()
        val keyboard = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
        val bottom = if (typing) keyboard + FIELD_GAP + FIELD_HEIGHT + 24.tdp else islandRoom()
        val place =
            Modifier.fillMaxSize().padding(start = margin, top = top, end = margin, bottom = bottom)
        val rows = state.rows
        when {
            state.query.isBlank() -> Hint(place)
            rows == null ->
                TouchSearching(Modifier.padding(start = margin, top = top + PHONE_RESULTS_TOP))
            state.failed -> Failed(place)
            rows.isEmpty() -> NoResults(state.query.trim(), place)
            else -> {
                val focus = rememberFocusMemory()
                LazyColumn(
                    Modifier.fillMaxSize().padding(top = top).nestedScroll(rememberCloseKeyboard()),
                    contentPadding = PaddingValues(top = PHONE_RESULTS_TOP, bottom = bottom),
                    verticalArrangement = Arrangement.spacedBy(22.tdp),
                ) {
                    items(rows, { it.kind }) { row -> ResultsRow(row, actions, focus, Modifier) }
                }
            }
        }
        if (typing) IslandField(state.query, actions, keyboard) { typing = false }
        else
            Island(
                IslandTab.Search,
                state.libraries,
                onHome = actions::back,
                onLibrary = actions::openLibrary,
                onSearch = { typing = true },
                query = state.query.trim(),
                onClear = {
                    actions.write("")
                    typing = true
                },
            )
    }
}

/** The island while the text is typed (PhSearch2), over the [keyboard]. [onTyped]: it closed. */
@Composable
private fun BoxScope.IslandField(
    query: String,
    actions: SearchActions,
    keyboard: Dp,
    onTyped: () -> Unit,
) {
    Box(
        Modifier.align(Alignment.BottomCenter)
            .padding(bottom = keyboard)
            .fillMaxWidth()
            .height(110.tdp)
            .background(FIELD_SHADE),
    )
    val field = remember { FocusRequester() }
    Box(
        Modifier.align(Alignment.BottomCenter)
            .padding(horizontal = 16.tdp)
            // The keyboard still comes up: the field waits above the system's bar.
            .padding(
                bottom = keyboard.coerceAtLeast(islandRoom() - FIELD_HEIGHT - 24.tdp) + FIELD_GAP,
            )
            .pointerInput(Unit) { detectTapGestures {} }
            .fillMaxWidth()
            .height(FIELD_HEIGHT),
    ) {
        // Under the field, whose ring goes over the round end of the island.
        Box(Modifier.matchParentSize().islandSurface())
        Row(
            Modifier.fillMaxSize().padding(start = 2.tdp, end = 4.tdp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IslandIcon(Icons.Sail, stringResource(Res.string.nav_home), actions::back)
            TouchQueryField(query, actions::write, field, Modifier.weight(1f), onTyped)
        }
    }
    LaunchedEffect(Unit) { field.requestFocus() }
}

/** A finger that scrolls the results, down or sideways, closes the keyboard. */
@Composable
private fun rememberCloseKeyboard(): NestedScrollConnection {
    val focusManager = LocalFocusManager.current
    return remember(focusManager) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) focusManager.clearFocus()
                return Offset.Zero
            }
        }
    }
}

/**
 * The text field of Search on a tablet: a box of 440 × 48 dp, the Search icon, the text, and a
 * cross that empties it once something is typed. Before typing, a grey "Search". While it is typed
 * in it has the gradient ring and the cursor; both go with the keyboard (TbLSearchIdle). A text
 * longer than the field shows its end and the cursor, as on the TV (board SeLong). Smaller on a
 * phone, where it is in the island (PhSearch2). [onTyped]: the field is no longer typed in.
 */
@Composable
private fun TouchQueryField(
    query: String,
    onQuery: (String) -> Unit,
    field: FocusRequester,
    modifier: Modifier,
    onTyped: () -> Unit = {},
) {
    val phone = LocalPhone.current
    val text = rememberTextFieldState(query)
    // The text last sent or received: what the keyboard writes goes to the search once, and only
    // a text set from outside replaces the field's, with the cursor at its end.
    val known = remember { arrayOf(query) }
    val send by rememberUpdatedState(onQuery)
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }
            .collect {
                if (it != known[0]) {
                    known[0] = it
                    send(it)
                }
            }
    }
    LaunchedEffect(query) {
        if (query != known[0]) {
            known[0] = query
            text.setTextAndPlaceCursorAtEnd(query)
        }
    }
    var typing by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    KeyboardClosedEffect { focusManager.clearFocus() }
    val style = if (phone) Type.FieldValue.sized(16) else Type.FormTitle.copy(fontSize = 24.tsp)
    val typed by rememberUpdatedState(onTyped)
    Row(
        modifier
            .height(if (phone) 52.tdp else 48.tdp)
            .touchField(typing, Colors.FieldFocused)
            .padding(start = 14.tdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Search, if (phone) 20.tdp else 22.tdp, Colors.TextSecondary)
        BasicTextField(
            state = text,
            modifier =
                Modifier.padding(start = 10.tdp).weight(1f).focusRequester(field).onFocusChanged {
                    // First told before it has the focus.
                    if (typing && !it.isFocused) typed()
                    typing = it.isFocused
                },
            textStyle = style,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = { focusManager.clearFocus() },
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(Colors.RingEnd),
            decorator = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (text.text.isEmpty())
                        BasicText(
                            stringResource(Res.string.search),
                            style =
                                style.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = Colors.NoImageIcon,
                                ),
                            maxLines = 1,
                        )
                    inner()
                }
            },
        )
        if (text.text.isNotEmpty()) {
            val label = stringResource(Res.string.search_clear)
            Box(
                Modifier.tap(Ripple(CircleShape)) {
                        text.clearText()
                        field.requestFocus()
                    }
                    .semantics {
                        role = Role.Button
                        contentDescription = label
                    }
                    .size(44.tdp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Clear, if (phone) 18.tdp else 20.tdp, Colors.TextSecondary)
            }
        }
    }
}

/** Searching, as board SeLoad: two rows of grey posters, then a row of grey episodes. */
@Composable
private fun TouchSearching(modifier: Modifier) {
    val label = stringResource(Res.string.search_searching)
    Column(
        // Cut at the screen's edge, as a row of results is.
        modifier
            .fillMaxWidth()
            .clipToBounds()
            .wrapContentWidth(Alignment.Start, unbounded = true)
            .semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(if (LocalPhone.current) 22.tdp else 28.tdp),
    ) {
        repeat(2) {
            TitledRowPlaceholder(130, 9) {
                PosterCardPlaceholder(size = PosterSize.Result, padded = true)
            }
        }
        TitledRowPlaceholder(160, 6) { EpisodeCardPlaceholder() }
    }
}

/** Width of the text field, in the centre of the screen (TbLSearch). */
private val FIELD_WIDTH = 440.tdp

/** Top of the first row of results, under the top of the field (TbLSearch: 108 − 24 dp). */
private val RESULTS_TOP = 84.tdp

/** Under the field, the results are cut this far from it. */
private val RESULTS_CLIP = 8.tdp

/** On a phone: the first row under the status bar; the field over the keyboard (PhSearch2). */
private val PHONE_RESULTS_TOP = 12.tdp
private val FIELD_HEIGHT = 60.tdp
private val FIELD_GAP = 10.tdp
private val FIELD_SHADE = Brush.verticalGradient(listOf(Color.Transparent, Colors.IslandShade))
