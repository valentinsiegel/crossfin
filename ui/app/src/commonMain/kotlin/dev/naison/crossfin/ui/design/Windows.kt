package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.offset
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.back
import dev.naison.crossfin.ui.resources.cancel
import dev.naison.crossfin.ui.resources.exit_leave
import dev.naison.crossfin.ui.resources.exit_text
import dev.naison.crossfin.ui.resources.exit_title
import dev.naison.crossfin.ui.resources.mark_unwatched
import dev.naison.crossfin.ui.resources.mark_watched
import dev.naison.crossfin.ui.resources.play
import dev.naison.crossfin.ui.resources.resume_at
import dev.naison.crossfin.ui.resources.start_over
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Window in the centre of the screen over a dark veil. Focus stays inside it, with its own focus
 * ring ([FocusRingArea]), unless [covered]: another window is open over it ("HDR formats"). Shown
 * through [WindowHost], it closes on Back, and opens and closes with the window animation of the
 * level in force. Touches do not go through it to the screen behind; on a phone or a tablet a tap
 * on the veil closes it. On a phone or a tablet a window taller than the screen scrolls under a
 * finger, 24 dp from the top and the bottom of the screen. On a phone every window is 312 dp wide
 * at most (PhSetWin), whatever its [width].
 */
@Composable
fun Window(
    width: Int,
    modifier: Modifier = Modifier,
    covered: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val animation = LocalWindowAnimation.current
    // The element that opened the window: the one focused when it appears.
    val trail = LocalRingTrail.current
    val opener = remember { trail?.last.takeIf { animation?.byKey == false } }
    var origin by remember { mutableStateOf(TransformOrigin.Center) }
    val shown = LocalScreenShown.current
    val touch = LocalTouch.current
    val phone = LocalPhone.current
    val panel = if (phone) width.bp.coerceAtMost(PHONE_WINDOW) else width.bp
    val close by rememberUpdatedState(LocalWindowClose.current.takeIf { touch })
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // The veil takes the touches, which otherwise reach the screen behind; the panel takes its
        // own, so that a tap on its texts does not close it.
        Box(
            Modifier.matchParentSize()
                .pointerInput(Unit) { detectTapGestures { close?.invoke() } }
                .then(
                    if (animation == null) Modifier
                    else Modifier.graphicsLayer { alpha = animation.scrim.value },
                )
                .background(Colors.Scrim),
        )
        FocusRingArea {
            Column(
                (if (touch) Modifier.padding(vertical = 24.tdp) else Modifier)
                    // While it closes, the focus goes back to the screen and cannot come in. While
                    // its screen leaves, the focus goes to the new screen.
                    .focusProperties {
                        onExit = {
                            if (animation?.closing != true && shown && !covered) cancelFocusChange()
                        }
                        onEnter = { if (animation?.closing == true) cancelFocusChange() }
                    }
                    .focusGroup()
                    .then(
                        if (animation == null) {
                            Modifier
                        } else {
                            Modifier.onPlaced { panel ->
                                    val centre = opener?.centreIn(panel) ?: return@onPlaced
                                    origin =
                                        TransformOrigin(
                                            centre.x / panel.size.width,
                                            centre.y / panel.size.height,
                                        )
                                }
                                .graphicsLayer {
                                    alpha = animation.alpha.value
                                    scaleX = animation.scale.value
                                    scaleY = animation.scale.value
                                    transformOrigin = origin
                                }
                        },
                    )
                    .width(panel)
                    .pointerInput(Unit) {}
                    .windowSurface()
                    .then(if (touch) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(
                        start = if (phone) 8.tdp else 16.bp,
                        top = if (phone) 18.tdp else 28.bp,
                        end = if (phone) 8.tdp else 16.bp,
                        bottom = if (phone) 8.tdp else 16.bp,
                    ),
                verticalArrangement = Arrangement.spacedBy(if (phone) 0.bp else 4.bp),
                content = content,
            )
        }
    }
}

/**
 * A window of a phone in the place of the island, over a dark veil: [title], with an arrow that
 * goes [onBack], then its lines (PhSortOpen, PhSortBy). Shown through [WindowHost], it grows out of
 * its bottom end, where the button that opens it is; a tap on the veil closes it.
 */
@Composable
fun Panel(title: String, onBack: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    val animation = LocalWindowAnimation.current
    val close by rememberUpdatedState(LocalWindowClose.current)
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { close?.invoke() } }
            .drawBehind { drawRect(Colors.IslandVeil, alpha = animation?.scrim?.value ?: 1f) }
            .padding(start = 16.tdp, top = statusBar() + 24.tdp, end = 16.tdp)
            .padding(bottom = islandBottom()),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.graphicsLayer {
                    alpha = animation?.alpha?.value ?: 1f
                    scaleX = animation?.scale?.value ?: 1f
                    scaleY = scaleX
                    transformOrigin = TransformOrigin(1f, 1f)
                }
                .widthIn(max = ISLAND_OPEN_WIDTH)
                .fillMaxWidth()
                .pointerInput(Unit) {}
                .islandSurface(Colors.IslandOpen, PANEL_SHAPE)
                .verticalScroll(rememberScrollState())
                .padding(start = 8.tdp, end = 8.tdp, bottom = 8.tdp),
        ) {
            Row(Modifier.height(52.tdp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack == null) Box(Modifier.width(16.tdp))
                else {
                    val label = stringResource(Res.string.back)
                    Box(
                        Modifier.tap(Ripple(CircleShape), onClick = onBack)
                            .semantics {
                                role = Role.Button
                                contentDescription = label
                            }
                            .size(48.tdp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Back, 20.tdp, Colors.Text)
                    }
                }
                BasicText(
                    title,
                    style = Type.MenuTitle.sized(15).copy(color = Colors.TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            content()
        }
    }
}

/** The thin line of a [Panel] over its last part, as the one of the island's picker. */
@Composable
fun PanelLine() {
    Box(Modifier.padding(top = 6.tdp).fillMaxWidth().height(1.tdp).background(Colors.IslandLine))
}

/**
 * The lines of a window or of a [Panel] that can be more than fit: they scroll, [LIST_ROWS_HEIGHT]
 * high at most, with a line more than the focused one in view, and fade into [fill], the window's
 * colour, on a side where lines are hidden (LiSortGenre, PhSortGenre).
 */
@Composable
fun ScrollingLines(fill: Color, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val phone = LocalPhone.current
    val fade = if (phone) 48.tdp else 72.bp
    val spec = remember(density, fade) { with(density) { PageScroll(fade.toPx(), fade.toPx()) } }
    // The focus ring is drawn outside its line: the strip that scrolls leaves it room.
    val room = if (LocalTouch.current) 0.bp else 16.bp
    val fades =
        remember(fill) {
            val clear = fill.copy(alpha = 0f)
            Brush.verticalGradient(listOf(fill, clear)) to
                Brush.verticalGradient(listOf(clear, fill))
        }
    Box(
        Modifier.layout { measurable, constraints ->
                val side = room.roundToPx()
                val placeable = measurable.measure(constraints.offset(horizontal = 2 * side))
                layout(placeable.width - 2 * side, placeable.height) { placeable.place(-side, 0) }
            }
            .heightIn(max = if (phone) 390.tdp else LIST_ROWS_HEIGHT)
            .drawWithContent {
                drawContent()
                // Inset, not a smaller rectangle: a gradient is as long as the whole drawing area.
                val rest = size.height - fade.toPx()
                if (rest > 0 && scroll.canScrollBackward)
                    inset(0f, 0f, 0f, rest) { drawRect(fades.first) }
                if (rest > 0 && scroll.canScrollForward)
                    inset(0f, rest, 0f, 0f) { drawRect(fades.second) }
            },
    ) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
            Column(
                Modifier.verticalScroll(scroll)
                    .padding(horizontal = room, vertical = if (phone) 0.bp else 4.bp),
                verticalArrangement = Arrangement.spacedBy(if (phone) 0.bp else 4.bp),
                content = content,
            )
        }
    }
}

/**
 * Shows the window that [content] draws for [value] while [value] is not null, and animates it in
 * and out (AnWinMin, AnWinNorm): at Normal it grows out of the element focused when it opened, or
 * out of its own centre with [byKey], for a window that a key opened, not an element ("Leave the
 * app?" after Back, AnWinKeyNorm). While it closes it keeps the last [value]. Opened again while it
 * closes, it is composed anew: its contents take the focus again, and it grows out of the element
 * focused now. At None it shows and goes at once. Back calls [onClose] while [value] is not null,
 * before the Back of the screen or of a window opened earlier; so does a tap on the veil on a phone
 * or a tablet, unless [closeOnVeil] is false.
 */
@Composable
fun <T : Any> WindowHost(
    value: T?,
    onClose: () -> Unit,
    byKey: Boolean = false,
    closeOnVeil: Boolean = true,
    content: @Composable (T) -> Unit,
) {
    // Added when the window opens: the handler added last is the first asked.
    if (value != null)
        NavigationBackHandler(
            rememberNavigationEventState(NavigationEventInfo.None),
            onBackCompleted = onClose,
        )
    val motion = LocalMotion.current
    // None while it closes.
    val close = onClose.takeIf { value != null && closeOnVeil }
    if (motion == Motion.None) {
        if (value != null)
            CompositionLocalProvider(LocalWindowClose provides close) { content(value) }
        return
    }
    val kept = remember { mutableStateOf<T?>(null) }
    SideEffect { if (value != null) kept.value = value }
    val animation = remember { WindowAnimation(byKey) }
    LaunchedEffect(value != null) {
        if (value != null) {
            animation.open(motion)
        } else if (kept.value != null) {
            animation.close(motion)
            kept.value = null
        }
    }
    val opens = remember { intArrayOf(0) }
    val opening = remember(value != null) { if (value != null) ++opens[0] else opens[0] }
    val shown = value ?: kept.value ?: return
    key(opening) {
        CompositionLocalProvider(
            LocalWindowAnimation provides animation,
            LocalWindowClose provides close,
        ) {
            content(shown)
        }
    }
}

/** [WindowHost] for a window shown while [shown] is true. */
@Composable
fun WindowHost(
    shown: Boolean,
    onClose: () -> Unit,
    byKey: Boolean = false,
    content: @Composable () -> Unit,
) = WindowHost(shown.takeIf { it }, onClose, byKey) { content() }

/**
 * The values a [Window] shown by a [WindowHost] is drawn with; also the player's menus, which have
 * no dark layer ([dims] false).
 */
@Stable
internal class WindowAnimation(val byKey: Boolean, private val dims: Boolean = true) {
    val scrim = Animatable(0f)
    val alpha = Animatable(0f)
    val scale = Animatable(AnWin.NORMAL_IN_SCALE)
    var closing by mutableStateOf(false)
        private set

    suspend fun open(motion: Motion) = coroutineScope {
        closing = false
        if (motion == Motion.Minimal) {
            scale.snapTo(1f)
            if (dims) launch { scrim.animateTo(1f, ease(AnWin.MINIMAL)) }
            alpha.animateTo(1f, ease(AnWin.MINIMAL))
        } else {
            if (dims) launch { scrim.animateTo(1f, ease(AnWin.NORMAL_IN)) }
            launch { alpha.animateTo(1f, ease(AnWin.NORMAL_OPAQUE)) }
            scale.animateTo(1f, ease(AnWin.NORMAL_IN))
        }
    }

    suspend fun close(motion: Motion) {
        closing = true
        coroutineScope {
            val millis = if (motion == Motion.Minimal) AnWin.MINIMAL else AnWin.NORMAL_OUT
            if (dims) launch { scrim.animateTo(0f, ease(millis)) }
            if (motion == Motion.Normal)
                launch { scale.animateTo(AnWin.NORMAL_OUT_SCALE, ease(millis)) }
            alpha.animateTo(0f, ease(millis))
        }
        scale.snapTo(AnWin.NORMAL_IN_SCALE)
    }
}

private val LocalWindowAnimation = staticCompositionLocalOf<WindowAnimation?> { null }

/** What a tap on the veil calls; null: nothing. */
private val LocalWindowClose = compositionLocalOf<(() -> Unit)?> { null }

/**
 * Window with the choices of a setting (boards SetPick2, SetAnimPick): its name, a text, one line
 * per choice, a check on the [current] one, where the focus starts. OK on a line calls [onChoose]
 * with its index; the caller closes it then, and on Back (NavWin). [checked]: the lines with a
 * check, for a window where OK turns each line on or off (board SetDisplayLibs). [details]: grey
 * text at the end of a line (SetAudioLang). [swatches]: a colour dot before each line's text
 * (SetSubsColour). [preview]: drawn between the text and the lines, with the index of the line
 * focused (SetSubsSize, SetSubsColour).
 */
@Composable
fun ChoiceWindow(
    title: String,
    text: String,
    choices: List<String>,
    current: Int,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
    checked: (Int) -> Boolean = { it == current },
    width: Int = 680,
    details: List<String?> = emptyList(),
    swatches: List<Color> = emptyList(),
    preview: (@Composable (focused: Int) -> Unit)? = null,
) {
    val focus = remember { FocusRequester() }
    var focused by remember { mutableIntStateOf(current) }
    Window(width, modifier) {
        WindowHeading(title, text)
        preview?.invoke(focused)
        choices.forEachIndexed { i, choice ->
            MenuRow(
                choice,
                { onChoose(i) },
                (if (i == current) Modifier.focusRequester(focus) else Modifier).onFocusChanged {
                    if (it.isFocused) focused = i
                },
                icon = Icons.Check.takeIf { checked(i) },
                detail = details.getOrNull(i),
                selected = checked(i),
                enlarge = false,
                swatch = swatches.getOrNull(i),
            )
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** "Leave the app?" window (board ExitAsk). Focus starts on Leave. */
@Composable
fun ExitWindow(onLeave: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) =
    ConfirmWindow(
        stringResource(Res.string.exit_title),
        stringResource(Res.string.exit_text),
        stringResource(Res.string.exit_leave),
        onLeave,
        onCancel,
        modifier,
        width = 620,
    )

/**
 * Window that asks to confirm an action: title, text, Cancel and [confirm] (boards ExitAsk,
 * SetSignOutAsk). Focus starts on [confirm].
 */
@Composable
fun ConfirmWindow(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    width: Int,
) =
    TextWindow(
        title,
        text,
        listOf(stringResource(Res.string.cancel) to onCancel, confirm to onConfirm),
        width,
        modifier,
    )

/**
 * Window of [width] px: title, grey text, [content], then [buttons] on the right; focus starts on
 * the last one. [textBottom], [buttonsTop]: the space under the text and over the buttons.
 */
@Composable
fun TextWindow(
    title: String,
    text: String,
    buttons: List<Pair<String, () -> Unit>>,
    width: Int,
    modifier: Modifier = Modifier,
    textBottom: Int = 18,
    buttonsTop: Int = 10,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val focus = remember { FocusRequester() }
    Window(width, modifier) {
        WindowHeading(title, text, textBottom)
        content()
        Row(
            Modifier.fillMaxWidth().padding(top = buttonsTop.bp, end = 8.bp, bottom = 4.bp),
            horizontalArrangement =
                Arrangement.spacedBy(if (LocalPhone.current) 10.tdp else 20.bp, Alignment.End),
        ) {
            buttons.forEachIndexed { i, (label, onClick) ->
                Button(
                    label,
                    onClick,
                    (if (i == buttons.lastIndex) Modifier.focusRequester(focus) else Modifier).then(
                        // A long word leaves room for the other button.
                        if (LocalPhone.current) Modifier.weight(1f, fill = false) else Modifier,
                    ),
                    size = ButtonSize.Window,
                    grey = true,
                )
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** The title of a window and the grey [text] under it, if any, with [bottom] px under them. */
@Composable
internal fun WindowHeading(title: String, text: String?, bottom: Int = 18) {
    val phone = LocalPhone.current
    val side = if (phone) 16.tdp else 20.bp
    val last = if (phone) 10.tdp else bottom.bp
    BasicText(
        title,
        Modifier.padding(start = side, end = side, bottom = if (text == null) last else 0.bp),
        style = windowTitle(),
    )
    if (text == null) return
    BasicText(
        text,
        Modifier.padding(
            start = side,
            top = if (phone) 4.tdp else 8.bp,
            end = side,
            bottom = last,
        ),
        style =
            (if (phone) Type.WindowText.sized(13, 18) else Type.WindowText).copy(
                color = Colors.TextSecondary,
            ),
    )
}

/** The style of a window's title; 20 dp on a phone (PhSetWin). */
@Composable
internal fun windowTitle() =
    if (LocalPhone.current) Type.WindowTitle.sized(20, 26) else Type.WindowTitle

/** State of an episode, which decides the lines of its action window. */
enum class EpisodeState {
    InProgress,
    NotWatched,
    Watched,
}

enum class EpisodeAction {
    Resume,
    StartOver,
    Play,
    MarkWatched,
    MarkUnwatched,
}

/**
 * Window opened by holding OK on an episode card (boards SdHoldProg, SdHoldNew, SdHoldSeen), or on
 * a "Continue watching" card, films included. [resumeAt]: the position text of an episode in
 * progress ("9:14"). Focus starts on the first line.
 */
@Composable
fun EpisodeActionsWindow(
    title: String,
    state: EpisodeState,
    onAction: (EpisodeAction) -> Unit,
    modifier: Modifier = Modifier,
    resumeAt: String = "",
) {
    val first = remember { FocusRequester() }
    val actions =
        when (state) {
            EpisodeState.InProgress ->
                listOf(EpisodeAction.Resume, EpisodeAction.StartOver, EpisodeAction.MarkWatched)
            EpisodeState.NotWatched -> listOf(EpisodeAction.Play, EpisodeAction.MarkWatched)
            EpisodeState.Watched -> listOf(EpisodeAction.Play, EpisodeAction.MarkUnwatched)
        }
    Window(560, modifier) {
        BasicText(
            title,
            Modifier.padding(start = 20.bp, end = 20.bp, bottom = 14.bp),
            style = windowTitle(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        actions.forEachIndexed { i, action ->
            val (icon, text) =
                when (action) {
                    EpisodeAction.Resume ->
                        Icons.Play to stringResource(Res.string.resume_at, resumeAt)
                    EpisodeAction.StartOver ->
                        Icons.StartOver to stringResource(Res.string.start_over)
                    EpisodeAction.Play -> Icons.Play to stringResource(Res.string.play)
                    EpisodeAction.MarkWatched ->
                        Icons.Check to stringResource(Res.string.mark_watched)
                    EpisodeAction.MarkUnwatched ->
                        Icons.Check to stringResource(Res.string.mark_unwatched)
                }
            MenuRow(
                text,
                { onAction(action) },
                if (i == 0) Modifier.focusRequester(first) else Modifier,
                icon = icon,
                enlarge = false,
            )
        }
    }
    LaunchedEffect(Unit) { first.requestFocus() }
}

/**
 * Width of a player menu, as drawn: most menus, the audio menu with long track names, and [Fit]: as
 * wide as its longest line, from [Normal] to [Wide] (HandNew14, Audio and Subtitles menus).
 */
enum class MenuWidth {
    Normal,
    Wide,
    Fit,
}

/**
 * Player menu panel: Audio, Subtitles, Playback options (boards MenuAudio, Menu1, PlMore2).
 * [count]: grey text after the title, "18 of 45" in a list that scrolls (board PlSubsLong).
 */
@Composable
fun MenuPanel(
    title: String,
    modifier: Modifier = Modifier,
    width: MenuWidth = MenuWidth.Normal,
    count: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .then(
                when (width) {
                    MenuWidth.Normal -> Modifier.width(MENU_NORMAL.bp)
                    MenuWidth.Wide -> Modifier.width(MENU_WIDE.bp)
                    MenuWidth.Fit ->
                        Modifier.widthIn(MENU_NORMAL.bp, MENU_WIDE.bp).width(IntrinsicSize.Max)
                },
            )
            .background(Colors.Menu, Corners.Window)
            .border(1.bp, Colors.WindowBorder, Corners.Window)
            .padding(start = 16.bp, top = 20.bp, end = 16.bp, bottom = 16.bp),
        verticalArrangement = Arrangement.spacedBy(4.bp),
    ) {
        Row(Modifier.padding(start = 20.bp, bottom = 8.bp)) {
            BasicText(title, Modifier.alignByBaseline(), style = Type.MenuTitle)
            if (count != null) {
                BasicText(
                    count,
                    Modifier.alignByBaseline().padding(start = 8.bp),
                    style = Type.MenuDetail.copy(color = Colors.TextSecondary),
                )
            }
        }
        content()
    }
}

/**
 * Line of a menu or window. [icon]: check mark of the current choice, or the action's icon; the
 * space stays empty without one. [detail]: grey text at the end. [arrow]: the line opens a list.
 * [enabled] false: dimmed and focus skips it. [enlarge]: 1.03 when focused, as in the player menus.
 * [iconSpace] false: no icon space, the text starts at the edge (SetAdvHdr). [outlined]: the line
 * whose window is open over this one, in semibold (SetAdvHdrPick). [arrowSize], [detailStyle]: 24
 * px and the Settings value size in the windows of Settings (SetAdvHdr). [swatch]: a colour dot
 * before the text (SetSubsColour). [semibold]: the user signed in (SwTbL2). [checked]: a checkbox
 * before the text, on or off (LiSortGenre). [wideDetail]: a long [detail] takes the room the text
 * leaves, then is cut (LiSortWin); else the text is cut. 52 dp high on a phone or a tablet
 * (TbPlayerMenu).
 */
@Composable
fun MenuRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    detail: String? = null,
    arrow: Boolean = false,
    selected: Boolean = false,
    enabled: Boolean = true,
    enlarge: Boolean = true,
    iconSpace: Boolean = true,
    outlined: Boolean = false,
    arrowSize: Int = 22,
    detailStyle: TextStyle = Type.MenuDetail,
    swatch: Color? = null,
    semibold: Boolean = false,
    checked: Boolean? = null,
    wideDetail: Boolean = false,
) {
    val phone = LocalPhone.current
    var focused by remember { mutableStateOf(false) }
    val content =
        when {
            focused -> Color.Black
            enabled -> Colors.Text
            else -> Colors.MenuDimmed
        }
    Row(
        modifier
            .focusClick(
                onClick,
                { focused = it },
                enabled,
                enlarge = if (enlarge) 1.03f else 1f,
                ripple = Ripple(Corners.Card),
            )
            .semantics {
                if (checked == null) {
                    role = Role.Button
                    this.selected = selected
                } else {
                    role = Role.Checkbox
                    toggleableState = ToggleableState(checked)
                }
            }
            .fillMaxWidth()
            .height(if (LocalTouch.current) 78.bp else 64.bp)
            .focusRing(focused, Corners.Card, ring = 4.bp)
            .background(if (focused) Colors.Text else Color.Transparent, Corners.Card)
            .selectedOutline(outlined && !focused, Corners.Card)
            .padding(horizontal = if (phone) 16.tdp else 20.bp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (phone) 12.tdp else 14.bp),
    ) {
        if (iconSpace) {
            val iconSize = if (phone) 20.tdp else 24.bp
            Box(Modifier.width(iconSize)) {
                if (icon != null) Icon(icon, iconSize, content)
            }
        }
        if (checked != null) Checkbox(checked, focused)
        if (swatch != null)
            Box(
                Modifier.size(28.bp)
                    .background(swatch, CircleShape)
                    .border(2.bp, Colors.SwatchBorder, CircleShape),
            )
        BasicText(
            text,
            if (wideDetail) Modifier else Modifier.weight(1f),
            style =
                (if (focused || outlined || semibold) Type.MenuRowFocused else Type.MenuRow).copy(
                    color = content,
                ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (detail != null) {
            val color =
                when {
                    focused -> Colors.FocusedSecondary
                    enabled -> Colors.TextSecondary
                    else -> Colors.MenuDimmed
                }
            BasicText(
                detail,
                if (wideDetail) Modifier.weight(1f) else Modifier,
                style =
                    detailStyle.copy(
                        color = color,
                        textAlign = if (wideDetail) TextAlign.End else TextAlign.Unspecified,
                    ),
                maxLines = 1,
                overflow = if (wideDetail) TextOverflow.Ellipsis else TextOverflow.Clip,
            )
        }
        if (arrow) Icon(Icons.ChevronRight, arrowSize.bp, content)
    }
}

/**
 * The box of a line that can be turned on: an outline, filled with a tick when [on]; black on a
 * [focused] line, which is white (LiSortGenre).
 */
@Composable
private fun Checkbox(on: Boolean, focused: Boolean) {
    val touch = LocalTouch.current
    val ink = if (focused) Color.Black else Colors.Text
    val shape = RoundedCornerShape(if (touch) 6.tdp else 8.bp)
    Box(
        Modifier.size(if (touch) 22.tdp else 30.bp)
            .then(
                if (on) Modifier.background(ink, shape)
                else
                    Modifier.border(
                        if (touch) 2.tdp else 2.bp,
                        if (focused) ink else Colors.CheckboxOutline,
                        shape,
                    ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (on)
            Icon(
                Icons.CheckBadge,
                if (touch) 14.tdp else 22.bp,
                if (focused) Colors.Text else Color.Black,
            )
    }
}

/** Thin line between groups of menu lines. */
@Composable
fun MenuDivider() {
    Box(
        Modifier.padding(horizontal = 20.bp, vertical = 8.bp)
            .fillMaxWidth()
            .height(1.bp)
            .background(Colors.MenuDivider),
    )
}

private val PANEL_SHAPE = RoundedCornerShape(28.tdp)

/** Height of the lines of LiSortGenre: a little less than 8. */
private val LIST_ROWS_HEIGHT = 540.bp

/** Width of a window on a phone. */
private val PHONE_WINDOW = 312.tdp

private const val MENU_NORMAL = 500
private const val MENU_WIDE = 820
