package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.util.lerp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.library_sort_filter
import dev.naison.crossfin.ui.resources.nav_home
import dev.naison.crossfin.ui.resources.nav_libraries
import dev.naison.crossfin.ui.resources.search
import dev.naison.crossfin.ui.resources.search_clear
import org.jetbrains.compose.resources.stringResource

/** The parts of the island. */
enum class IslandTab {
    Home,
    Libraries,
    Search,
}

/**
 * The navigation of a phone, over the page (PhNavA): a pill at the bottom of the screen with Home,
 * Libraries and Search; the [current] one is outlined with its name. In a library that name is the
 * one of the library open ([libraryId], PhLib2); in Search it is the [query] typed, if any, with a
 * cross that clears it (PhSearch2Idle).
 *
 * A tap on Libraries, or on the name of the library open, opens the picker in the island: one line
 * for each of [libraries], over the dimmed page (PhPickUp1 to PhPickUp3, PhLibPick). A tap on a
 * line opens that library; Back, a tap outside or on Libraries closes the picker.
 *
 * [onFilter], [filterCount]: the round button "Sort and filter" of a library, at the end of the
 * island (PhSortBtn), which the picker covers.
 */
@Composable
fun BoxScope.Island(
    current: IslandTab,
    libraries: List<Library>,
    onHome: () -> Unit,
    onLibrary: (Library) -> Unit,
    onSearch: () -> Unit,
    libraryId: String? = null,
    query: String = "",
    onClear: () -> Unit = {},
    onFilter: (() -> Unit)? = null,
    filterCount: Int = 0,
) {
    var open by remember { mutableStateOf(false) }
    val close = { open = false }
    if (open)
        NavigationBackHandler(
            rememberNavigationEventState(NavigationEventInfo.None),
            onBackCompleted = close,
        )
    val transition = updateTransition(open)
    val motion = LocalMotion.current
    val growth by
        transition.animateFloat({
            motion.pickSpec(
                ease(if (targetState) AnPick.NORMAL_OPEN else AnPick.NORMAL_CLOSE),
                minimal = snap(),
            )
        }) {
            if (it) 1f else 0f
        }
    val veil by
        transition.animateFloat({
            motion.pickSpec(
                tween(
                    if (targetState) AnPick.NORMAL_OPEN else AnPick.NORMAL_CLOSE,
                    easing = LinearEasing,
                ),
            )
        }) {
            if (it) 1f else 0f
        }
    val list by
        transition.animateFloat({
            motion.pickSpec(
                if (targetState) ease(AnPick.NORMAL_LIST_IN, AnPick.NORMAL_LIST_DELAY)
                else ease(AnPick.NORMAL_LIST_OUT),
            )
        }) {
            if (it) 1f else 0f
        }
    val moving = transition.currentState != transition.targetState
    IslandShade()
    if (open || moving)
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = veil }
                .background(Colors.IslandVeil)
                .then(
                    if (open) Modifier.pointerInput(Unit) { detectTapGestures { close() } }
                    else Modifier,
                ),
        )
    BesideIsland(
        Modifier.align(Alignment.BottomCenter).padding(bottom = islandBottom()),
        { growth },
        button = {
            if (onFilter != null && !open)
                IslandFilter(filterCount, onFilter, Modifier.graphicsLayer { alpha = 1f - growth })
        },
    ) {
        Layout(
            content = {
                Box(Modifier.graphicsLayer { alpha = list }) {
                    if (open || moving)
                        Picker(libraries, libraryId, enabled = open) {
                            close()
                            onLibrary(it)
                        }
                }
                Box {
                    // The row in use is drawn last: it is the one a finger touches.
                    listOf(!open, open).forEach { picking ->
                        key(picking) {
                            val opacity by
                                transition.animateFloat({
                                    motion.pickSpec(
                                        if (targetState == picking)
                                            ease(AnPick.NORMAL_ROW_IN, AnPick.NORMAL_ROW_DELAY)
                                        else ease(AnPick.NORMAL_ROW_OUT),
                                    )
                                }) {
                                    if (it == picking) 1f else 0f
                                }
                            if (picking == open || moving)
                                Box(Modifier.graphicsLayer { alpha = opacity }) {
                                    IslandRow(
                                        if (picking) IslandTab.Libraries else current,
                                        libraries
                                            .firstOrNull { it.id == libraryId }
                                            ?.name
                                            .takeIf { !picking },
                                        query
                                            .takeIf { !picking && current == IslandTab.Search }
                                            .orEmpty(),
                                        onHome = {
                                            close()
                                            if (current != IslandTab.Home) onHome()
                                        },
                                        onLibraries = { if (libraries.isNotEmpty()) open = !open },
                                        onSearch = {
                                            close()
                                            onSearch()
                                        },
                                        onClear,
                                    )
                                }
                        }
                    }
                }
            },
            modifier =
                // Over the veil and the page: a tap between two buttons goes no further.
                Modifier.pointerInput(Unit) { detectTapGestures {} }
                    .islandSurface(if (open || moving) Colors.IslandOpen else Colors.Island),
        ) { (picker, row), constraints ->
            val side = 16.tdp.roundToPx()
            val most = (constraints.maxWidth - 2 * side).coerceAtLeast(0)
            val height = ISLAND_HEIGHT.roundToPx()
            val rowPlaced = row.measure(Constraints(maxWidth = most, maxHeight = height))
            // A tenth of the screen stays free above; more libraries than fit scroll.
            val room = (constraints.maxHeight * 9 / 10).coerceAtLeast(height)
            val openWidth = minOf(ISLAND_OPEN_WIDTH.roundToPx(), most)
            val pickerPlaced =
                picker.measure(Constraints(maxWidth = openWidth, maxHeight = room - height))
            val closedWidth =
                (rowPlaced.width + 12.tdp.roundToPx()).coerceIn(
                    minOf(CLOSED_WIDTH.roundToPx(), most),
                    most,
                )
            val width = lerp(closedWidth, openWidth, growth)
            val total = height + lerp(0, pickerPlaced.height, growth)
            layout(width, total) {
                pickerPlaced.place(
                    (width - pickerPlaced.width) / 2,
                    total - height - pickerPlaced.height,
                )
                rowPlaced.place((width - rowPlaced.width) / 2, total - height)
            }
        }
    }
}

/**
 * The [island] with the [button] 8 dp after it, both in the centre; as the island grows into the
 * picker ([growth]), it takes the button's place.
 */
@Composable
private fun BesideIsland(
    modifier: Modifier,
    growth: () -> Float,
    button: @Composable () -> Unit,
    island: @Composable () -> Unit,
) {
    Layout(
        content = {
            Box { button() }
            Box { island() }
        },
        modifier = modifier,
    ) { (after, main), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val buttonPlaced = after.measure(loose)
        val taken =
            if (buttonPlaced.width == 0) 0
            else lerp(buttonPlaced.width + 8.tdp.roundToPx(), 0, growth())
        val islandPlaced = main.measure(loose.copy(maxWidth = loose.maxWidth - taken))
        layout(islandPlaced.width + taken, islandPlaced.height) {
            buttonPlaced.place(
                islandPlaced.width + taken - buttonPlaced.width,
                islandPlaced.height - (ISLAND_HEIGHT.roundToPx() + buttonPlaced.height) / 2,
            )
            islandPlaced.place(0, 0)
        }
    }
}

/** "Sort and filter": a round button with the surface of the island (PhSortBtn). */
@Composable
private fun IslandFilter(count: Int, onClick: () -> Unit, modifier: Modifier) {
    val label = stringResource(Res.string.library_sort_filter)
    Box(modifier) {
        Box(
            Modifier.size(58.tdp)
                .islandSurface(shape = CircleShape)
                .tap(Ripple(CircleShape), onClick = onClick)
                .semantics {
                    role = Role.Button
                    contentDescription = label
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filter, 22.tdp, Colors.Text)
        }
        if (count > 0) FilterBadge(count, Modifier.align(Alignment.TopEnd), 18.tdp, 11.tsp)
    }
}

/** The black shade at the bottom of the page, behind the island. */
@Composable
private fun BoxScope.IslandShade() {
    Box(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(150.tdp).background(SHADE),
    )
}

/**
 * The fill, the outline and the shadow of the island, and of what takes its place: the Search
 * field, a [Panel].
 */
internal fun Modifier.islandSurface(
    fill: Color = Colors.Island,
    shape: Shape = ISLAND_SHAPE,
): Modifier =
    dropShadow(
            shape,
            Shadow(
                radius = 24.tdp,
                color = Colors.IslandShadow,
                offset = DpOffset(0.tdp, 8.tdp),
            ),
        )
        .clip(shape)
        .background(fill)
        .border(1.tdp, Colors.IslandBorder, shape)

/**
 * Space under the island: 28 dp, over the gesture handle; over the buttons of the system when it
 * shows them.
 */
@Composable
internal fun islandBottom(): Dp =
    (WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding() + 4.tdp).coerceAtLeast(
        28.tdp,
    )

/** What a page keeps free at its end, so that its last line can be read above the island. */
@Composable internal fun islandRoom(): Dp = islandBottom() + ISLAND_HEIGHT + 24.tdp

/** Home, Libraries, Search. [name]: of the library open. */
@Composable
private fun IslandRow(
    current: IslandTab,
    name: String?,
    query: String,
    onHome: () -> Unit,
    onLibraries: () -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
) {
    Row(
        // The buttons are 5 dp over the bottom of the island, inside its outline.
        Modifier.height(ISLAND_HEIGHT),
        horizontalArrangement = Arrangement.spacedBy(4.tdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IslandButton(
            Icons.Sail,
            stringResource(Res.string.nav_home),
            current == IslandTab.Home,
            onHome,
        )
        val libraries = stringResource(Res.string.nav_libraries)
        if (name == null)
            IslandButton(
                Icons.Libraries,
                libraries,
                current == IslandTab.Libraries,
                onLibraries,
            )
        else
            CurrentButton(Icons.Libraries, name, onLibraries, Modifier.weight(1f, fill = false)) {
                Icon(Icons.ArrowUp, 16.tdp, Colors.TextSecondary)
                Box(Modifier.size(12.tdp))
            }
        if (query.isBlank())
            IslandButton(
                Icons.Search,
                stringResource(Res.string.search),
                current == IslandTab.Search,
                onSearch,
            )
        else
            CurrentButton(Icons.Search, query, onSearch, Modifier.weight(1f, fill = false)) {
                val label = stringResource(Res.string.search_clear)
                Box(
                    Modifier.tap(Ripple(CircleShape), onClick = onClear)
                        .semantics {
                            role = Role.Button
                            contentDescription = label
                        }
                        .size(36.tdp, 40.tdp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Clear, 16.tdp, Colors.TextSecondary)
                }
                Box(Modifier.size(2.tdp))
            }
    }
}

@Composable
private fun IslandButton(icon: ImageVector, name: String, current: Boolean, onClick: () -> Unit) {
    if (current) return CurrentButton(icon, name, onClick) { Box(Modifier.size(16.tdp)) }
    IslandIcon(icon, name, onClick)
}

/** An icon alone, 56 × 48 dp; also Home beside the Search field (PhSearch2). */
@Composable
internal fun IslandIcon(icon: ImageVector, name: String, onClick: () -> Unit) {
    Box(
        Modifier.tap(Ripple(Corners.Full), onClick = onClick)
            .semantics {
                role = Role.Tab
                contentDescription = name
            }
            .size(56.tdp, 48.tdp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, 22.tdp, Colors.Text)
    }
}

/** The current part: outlined, its icon and its name, then [end]. */
@Composable
private fun CurrentButton(
    icon: ImageVector,
    name: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    end: @Composable () -> Unit,
) {
    Row(
        modifier
            .tap(Ripple(Corners.Full), onClick = onClick)
            .semantics {
                role = Role.Tab
                selected = true
            }
            .height(48.tdp)
            .border(2.tdp, Colors.Selected, Corners.Full)
            // The board's paddings are inside the 2 dp outline.
            .padding(start = 16.tdp, end = 2.tdp),
        horizontalArrangement = Arrangement.spacedBy(8.tdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, 22.tdp, Colors.Text)
        BasicText(
            name,
            Modifier.weight(1f, fill = false),
            style = Type.TabCurrent.sized(15),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically) { end() }
    }
}

/** "Libraries" and a line for each library; the one open has a tick (PhPickUp3, PhLibPick). */
@Composable
private fun Picker(
    libraries: List<Library>,
    libraryId: String?,
    enabled: Boolean,
    onLibrary: (Library) -> Unit,
) {
    Column(
        Modifier.padding(horizontal = 8.tdp)
            .fillMaxWidth()
            .drawBehind {
                val line = 1.tdp.toPx()
                drawRect(
                    Colors.IslandLine,
                    Offset(0f, size.height - line),
                    Size(size.width, line),
                )
            }
            .padding(bottom = 6.tdp),
    ) {
        Box(
            Modifier.height(44.tdp).padding(horizontal = 16.tdp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicText(
                stringResource(Res.string.nav_libraries),
                style = Type.MenuTitle.sized(15).copy(color = Colors.TextSecondary),
            )
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            libraries.forEach { library ->
                val current = library.id == libraryId
                Row(
                    Modifier.then(
                            if (enabled) Modifier.tap(Ripple(LINE_SHAPE)) { onLibrary(library) }
                            else Modifier,
                        )
                        .semantics {
                            role = Role.Button
                            selected = current
                        }
                        .fillMaxWidth()
                        .height(52.tdp)
                        .padding(horizontal = 16.tdp),
                    horizontalArrangement = Arrangement.spacedBy(12.tdp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // From Home no library is open: the names start at the edge.
                    if (libraryId != null)
                        Box(Modifier.size(20.tdp)) {
                            if (current) Icon(Icons.Check, 20.tdp, Colors.Text)
                        }
                    BasicText(
                        library.name,
                        style = Type.MenuRowFocused.sized(16),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** [normal] at Normal, [minimal] at Minimal, at once at None. */
private fun <T> Motion.pickSpec(
    normal: FiniteAnimationSpec<T>,
    minimal: FiniteAnimationSpec<T> = ease(AnWin.MINIMAL),
): FiniteAnimationSpec<T> = spec(normal, minimal)

private val ISLAND_HEIGHT = 60.tdp
private val CLOSED_WIDTH = 240.tdp
internal val ISLAND_OPEN_WIDTH = 328.tdp
private val ISLAND_SHAPE = RoundedCornerShape(30.tdp)
private val LINE_SHAPE = RoundedCornerShape(14.tdp)

private val SHADE = Brush.verticalGradient(listOf(Color.Transparent, Colors.IslandShade))
