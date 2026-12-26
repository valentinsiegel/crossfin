package dev.naison.crossfin.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import dev.naison.crossfin.ui.design.AnDown
import dev.naison.crossfin.ui.design.AnScrub
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.MenuRow
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.TouchCorners
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.ease
import dev.naison.crossfin.ui.design.positionText
import dev.naison.crossfin.ui.design.statusBar
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.tsp
import dev.naison.crossfin.ui.design.unavailable
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.back
import dev.naison.crossfin.ui.resources.play
import dev.naison.crossfin.ui.resources.player_audio
import dev.naison.crossfin.ui.resources.player_jump_back
import dev.naison.crossfin.ui.resources.player_jump_forward
import dev.naison.crossfin.ui.resources.player_more_below
import dev.naison.crossfin.ui.resources.player_next_episode
import dev.naison.crossfin.ui.resources.player_options
import dev.naison.crossfin.ui.resources.player_pause
import dev.naison.crossfin.ui.resources.player_previous_episode
import dev.naison.crossfin.ui.resources.player_subtitles
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/*
 * The player on a phone or a tablet (boards TbPlayer, TbPlayerMenu, TbPlayerScrub; tablet rules).
 * The state and the actions are the TV's. Nothing has the focus: a control answers a tap.
 */

/**
 * The gestures on the picture, under the controls. Tap: shows the controls, or hides them; with a
 * menu open, closes it as Back does. Double tap: jumps back on the left half, forward on the right
 * half, by "Jump length". Vertical swipe: the screen's brightness on the left half, the volume on
 * the right half; the height of the screen is the whole range. Nothing is drawn for a gesture.
 */
@Composable
internal fun TouchGestures(state: PlayerUiState, actions: PlayerActions) {
    val levels = rememberDeviceLevels()
    val controls by rememberUpdatedState(state.controls)
    Box(
        Modifier.fillMaxSize()
            .pointerInput(levels) {
                var left = false
                var level = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        left = isLeftHalf(it.x, size.width)
                        level = if (left) levels.brightness else levels.volume
                    },
                ) { _, moved ->
                    level = swipedLevel(level, moved, size.height)
                    if (left) levels.brightness = level else levels.volume = level
                }
            }
            .pointerInput(actions) {
                detectTapGestures(
                    onDoubleTap = {
                        if (isLeftHalf(it.x, size.width)) actions.jumpBack()
                        else actions.jumpForward()
                    },
                    onTap = { if (controls) actions.back() else actions.showControls() },
                )
            },
    )
}

/**
 * A touch anywhere in the player counts as a key ([PlayerActions.onKey]): the controls stay their
 * time more, and the count of "Ask if you're still watching" starts again.
 */
internal fun Modifier.touchIsActivity(actions: PlayerActions) =
    pointerInput(actions) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            actions.onKey()
        }
    }

/** True when [x] is in the left half of a screen [width] px wide. */
internal fun isLeftHalf(x: Float, width: Int) = x < width / 2f

/**
 * The brightness or the volume, from 0 to 1, after the finger [moved] px down (up is negative) from
 * [level] on a screen [height] px high.
 */
internal fun swipedLevel(level: Float, moved: Float, height: Int) =
    (level - moved / height).coerceIn(0f, 1f)

/** The time at [x] px of a progress bar [width] px wide. */
internal fun barTime(x: Float, width: Int, duration: Duration): Duration =
    duration * (x / width).coerceIn(0f, 1f).toDouble()

/** The subtitle delay at [x] px of its slider [width] px wide, a whole number of steps. */
internal fun delayAt(x: Float, width: Int): Duration {
    val steps = (DELAY_MAX / DELAY_STEP).roundToInt()
    return DELAY_STEP * ((x / width * 2 - 1).coerceIn(-1f, 1f) * steps).roundToInt()
}

/** A tap or a drag on the subtitle delay slider sets the delay under the finger. */
internal fun Modifier.delayDrag(onDelay: (Duration) -> Unit) =
    pointerInput(onDelay) {
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            onDelay(delayAt(down.position.x, size.width))
            drag(down.id) {
                it.consume()
                onDelay(delayAt(it.position.x, size.width))
            }
        }
    }

/** Subtitles' bottom while the controls show, board px of the TV: 148 dp (TbPlayer). */
internal const val TOUCH_SUBTITLE_BOTTOM = 222

/** Heights of the top and bottom shades of the controls (TbPlayer). */
internal val TouchTopShade = 240.tdp
internal val TouchBottomShade = 480.tdp

/** Side margin of the player (TbPlayer). */
private val Margin = 48.tdp

/** Back, top left (TbPlayer): leaves the player. */
@Composable
internal fun TouchPlayerBack(actions: PlayerActions) {
    RoundButton(
        stringResource(Res.string.back),
        actions::leavePlayer,
        Modifier.offset(Margin, statusBar() + 16.tdp),
    ) {
        Icon(Icons.Back, 22.tdp, it)
    }
}

/**
 * How far the rows under the controls are scrolled up by the finger, in px (TbPlayerInfo). At 0 the
 * rows are below the screen.
 */
@Stable
internal class RowsScroll {
    var offset by mutableFloatStateOf(0f)
        private set

    /** The end of the scroll, and where the arrow button stops: the first row under the titles. */
    var end by mutableFloatStateOf(0f)
    var firstStop by mutableFloatStateOf(0f)

    val open by derivedStateOf { offset > 0f }

    val state = ScrollableState { moved ->
        val before = offset
        offset = (before - moved).coerceIn(0f, end)
        before - offset
    }

    suspend fun showFirst(motion: Motion) {
        val distance = firstStop.coerceAtMost(end) - offset
        if (motion == Motion.Normal) state.animateScrollBy(-distance, ease(AnDown.NORMAL))
        else state.scrollBy(-distance)
    }

    fun reset() {
        offset = 0f
    }
}

/**
 * The controls (TbPlayer): Back and the titles at the top; the times, the progress bar and the
 * buttons at the bottom. Pause or Play has the white fill. A finger on the bar scrubs
 * (TbPlayerScrub): the buttons hide, the TV's row of preview pictures shows at two thirds, and
 * playback jumps when the finger leaves. The arrow button brings up the rows of chapters, guests
 * and cast, which then follow the finger; the controls leave with them under the titles and the
 * video is dimmed (TbPlayerInfo). No clock. [show] and [presence]: as the TV's controls. [scroll]:
 * of the rows.
 */
@Composable
internal fun BoxScope.TouchControls(
    state: PlayerUiState,
    actions: PlayerActions,
    position: () -> Duration,
    show: Int,
    presence: Presence<*>,
    scroll: RowsScroll,
) {
    val rows = playerRows(state)
    val canScroll = rows.isNotEmpty() && state.scrub == null && state.menu == null
    LaunchedEffect(canScroll) { if (!canScroll) scroll.reset() }
    DisposableEffect(scroll) { onDispose { scroll.reset() } }
    val scope = rememberCoroutineScope()
    val motion = LocalMotion.current
    val bar = statusBar()
    val firstTop = bar + 116.tdp
    if (scroll.open)
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    alpha =
                        presence.progress *
                            (scroll.offset / (size.height - firstTop.toPx())).coerceIn(0f, 1f)
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .background(Colors.PlayerRowsVeil),
        )
    Box(
        Modifier.fillMaxSize()
            // Only with the rows up: before, a swipe is the brightness or the volume.
            .then(
                if (scroll.open)
                    Modifier.scrollable(scroll.state, Orientation.Vertical).pointerInput(actions) {
                        detectTapGestures { actions.back() }
                    }
                else Modifier,
            )
            .fadedUnderTitles(bar + 92.tdp, 24.tdp) { scroll.open },
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = -scroll.offset }) {
            BottomPart(state, actions, position, presence) {
                scope.launch { scroll.showFirst(motion) }
            }
            if (canScroll)
                Column(
                    Modifier.belowScreen(scroll, firstTop)
                        .controlsLayer(presence, top = false)
                        .fillMaxWidth()
                        .padding(bottom = 32.tdp),
                    verticalArrangement = Arrangement.spacedBy(32.tdp),
                ) {
                    rows.forEach { RowOf(it, state, position, actions, Margin) }
                }
        }
    }
    Box(Modifier.fillMaxWidth().height(TouchTopShade).controlsLayer(presence, top = true)) {
        TouchPlayerBack(actions)
        val title = state.title
        if (title != null) {
            Column(Modifier.offset(108.tdp, bar + 14.tdp)) {
                PlayerTitleText(title.title, Type.PlayerTitle.sized(22, 26), show)
                titleLine(title)?.let {
                    BasicText(
                        it,
                        style = Type.PlayerLine.sized(15, 20),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Puts the rows under the screen, at their own height, and tells [scroll] how far they go: the
 * arrow button brings the first one to [firstTop].
 */
private fun Modifier.belowScreen(scroll: RowsScroll, firstTop: Dp) =
    layout { measurable, constraints ->
        val placeable =
            measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val height = constraints.maxHeight
        scroll.end = placeable.height.toFloat()
        scroll.firstStop = height - firstTop.toPx()
        layout(constraints.maxWidth, height) { placeable.place(0, height) }
    }

/** The bar with its times, and the buttons or the preview pictures. [onMore]: the arrow button. */
@Composable
private fun BoxScope.BottomPart(
    state: PlayerUiState,
    actions: PlayerActions,
    position: () -> Duration,
    presence: Presence<*>,
    onMore: () -> Unit,
) {
    // Its top is above the chapter name of the preview pictures.
    Box(
        Modifier.align(Alignment.BottomStart)
            .fillMaxWidth()
            .height((800 - BOTTOM_TOP).tdp)
            .controlsLayer(presence, top = false),
    ) {
        val scrub = state.scrub
        val trickplay = state.trickplay
        val interval = trickplay?.interval ?: PlayerViewModel.SCRUB_STEPS.first()
        val scrubTime = scrub?.let { interval * it.index }
        val duration = state.duration
        // The buttons and the pictures cross-fade as on the TV (AnScrub).
        val spec =
            ease<Float>(AnScrub.NORMAL).takeIf {
                LocalMotion.current == Motion.Normal && trickplay != null
            }
        val pictures = rememberPresence(scrub.takeIf { trickplay != null }, spec, spec)
        val buttons = rememberPresence(Unit.takeIf { scrub == null }, spec, spec)
        val picturesScrub = pictures.value
        if (picturesScrub != null && trickplay != null) {
            TvBoard(27.tdp, Modifier.graphicsLayer { alpha = pictures.progress }) {
                ScrubRow(
                    trickplay,
                    picturesScrub,
                    chapterAt(state.chapters, interval * picturesScrub.index),
                )
            }
        }
        if (scrubTime != null && trickplay == null)
            TvBoard(57.tdp) { ScrubTexts(scrubTime, chapterAt(state.chapters, scrubTime)) }
        Times(scrubTime, position, duration)
        val chapters = state.chapters.map { it.start }
        // 44 dp high around the 6 dp bar, for the finger.
        Box(
            Modifier.offset(y = (699 - 22 - BOTTOM_TOP).tdp)
                .padding(horizontal = Margin)
                .fillMaxWidth()
                .height(44.tdp)
                .then(
                    if (duration == null) Modifier
                    else
                        Modifier.pointerInput(actions, duration) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                down.consume()
                                actions.scrubTo(barTime(down.position.x, size.width, duration))
                                drag(down.id) {
                                    it.consume()
                                    actions.scrubTo(barTime(it.position.x, size.width, duration))
                                }
                                actions.scrubDropped()
                            }
                        },
                ),
            contentAlignment = Alignment.Center,
        ) {
            TouchBar(scrubTime, position, duration, state, chapters)
        }
        if (buttons.value != null)
            Box(Modifier.graphicsLayer { alpha = buttons.progress }) {
                Buttons(state, actions, onMore)
            }
    }
}

/**
 * The TV's board (1920 × 1080 px, two thirds of its size on a tablet) in the middle of the screen,
 * its bottom [bottom] above the screen's.
 */
@Composable
private fun BoxScope.TvBoard(
    bottom: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        Modifier.align(Alignment.BottomCenter)
            .padding(bottom = bottom)
            .wrapContentSize(Alignment.BottomCenter, unbounded = true)
            .size(1920.bp, 1080.bp)
            .then(modifier),
        content = content,
    )
}

/** Top of the bottom part of the controls, dp from the top of the 800 dp board. */
private const val BOTTOM_TOP = 400

/** The bar, which alone redraws as the position moves; the knob grows under the finger. */
@Composable
private fun TouchBar(
    scrubTime: Duration?,
    position: () -> Duration,
    duration: Duration?,
    state: PlayerUiState,
    chapters: List<Duration>,
) {
    ProgressBar(
        scrubTime ?: position(),
        duration,
        segments = state.segments,
        chapters = chapters,
        height = 6.tdp,
        knob = if (scrubTime != null) 22.tdp else 14.tdp,
        halo = if (scrubTime != null) 8.tdp else 0.tdp,
    )
}

/** The times above the ends of the bar: of the position, or of the time under a finger. */
@Composable
private fun Times(scrubTime: Duration?, position: () -> Duration, duration: Duration?) {
    Row(
        Modifier.offset(y = (666 - BOTTOM_TOP).tdp).padding(horizontal = Margin).fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val style = Type.PlayerTime.sized(16, 20)
        if (scrubTime != null) BasicText(positionText(scrubTime), style = style)
        else PositionTime(position, style)
        duration?.let {
            RemainingText(if (scrubTime != null) ({ scrubTime }) else position, it, style)
        }
    }
}

/** The playing position as text; only this text redraws as the position moves. */
@Composable
private fun PositionTime(position: () -> Duration, style: TextStyle) {
    BasicText(positionText(position()), style = style)
}

/**
 * The buttons (TbPlayer): previous episode, −10, Pause or Play, +10, next episode at the left;
 * Audio, Subtitles and the playback options at the right; in the middle, the arrow to the rows
 * under them ([onMore]). The button of an open menu has the selected outline (TbPlayerMenu).
 */
@Composable
private fun Buttons(state: PlayerUiState, actions: PlayerActions, onMore: () -> Unit) {
    ButtonsRow(
        Modifier.offset(y = (728 - BOTTOM_TOP).tdp).padding(horizontal = Margin).fillMaxWidth(),
        middle =
            if (playerRows(state).isEmpty()) null
            else {
                {
                    RoundButton(stringResource(Res.string.player_more_below), onMore) {
                        Icon(Icons.ArrowDown, 22.tdp, it)
                    }
                }
            },
        end = { EndButtons(state, actions) },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.tdp)) {
            if (state.episode) {
                RoundButton(
                    stringResource(Res.string.player_previous_episode),
                    actions::previous,
                    enabled = state.previous != null,
                ) {
                    Icon(Icons.PreviousEpisode, 22.tdp, it)
                }
            }
            val jump = state.jump.inWholeSeconds.toInt()
            val jumpStyle = Type.PlayerJump.sized(15)
            RoundButton(stringResource(Res.string.player_jump_back, jump), actions::jumpBack) {
                BasicText("−$jump", style = jumpStyle.copy(color = it))
            }
            RoundButton(
                stringResource(if (state.playing) Res.string.player_pause else Res.string.play),
                actions::playPause,
                primary = true,
            ) {
                Icon(if (state.playing) Icons.Pause else Icons.PlayerPlay, 22.tdp, it)
            }
            RoundButton(
                stringResource(Res.string.player_jump_forward, jump),
                actions::jumpForward,
            ) {
                BasicText("+$jump", style = jumpStyle.copy(color = it))
            }
            if (state.episode) {
                RoundButton(
                    stringResource(Res.string.player_next_episode),
                    actions::next,
                    enabled = state.next != null,
                ) {
                    Icon(Icons.NextEpisode, 22.tdp, it)
                }
            }
        }
    }
}

/** Audio, Subtitles, the playback options. */
@Composable
private fun EndButtons(state: PlayerUiState, actions: PlayerActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.tdp)) {
        PillButton(
            stringResource(Res.string.player_audio),
            Icons.Audio,
            state.menu == PlayerMenu.Audio,
        ) {
            actions.openMenu(PlayerMenu.Audio)
        }
        PillButton(
            stringResource(Res.string.player_subtitles),
            Icons.Subtitles,
            state.menu == PlayerMenu.Subtitles,
        ) {
            actions.openMenu(PlayerMenu.Subtitles)
        }
        RoundButton(
            stringResource(Res.string.player_options),
            { actions.openMenu(PlayerMenu.Options) },
            open =
                state.menu == PlayerMenu.Options ||
                    state.menu == PlayerMenu.Speed ||
                    state.menu == PlayerMenu.Quality,
        ) {
            Icon(Icons.Settings, 22.tdp, it)
        }
    }
}

/**
 * Round button of the controls, 48 dp: white at 14 %; [primary], the main action: white with a
 * black icon; [open]: its menu shows, outline and no fill. Not [enabled]: dimmed, no tap.
 */
@Composable
private fun RoundButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    open: Boolean = false,
    content: @Composable (Color) -> Unit,
) {
    Box(
        modifier
            .unavailable(!enabled)
            .then(if (enabled) Modifier.tap(onClick = onClick) else Modifier)
            .semantics {
                role = Role.Button
                contentDescription = label
                if (!enabled) disabled()
            }
            .size(48.tdp)
            .controlFill(primary, open),
        contentAlignment = Alignment.Center,
    ) {
        content(if (primary) Color.Black else Colors.Text)
    }
}

/** Audio, Subtitles: 48 dp high, icon and text. [open]: its menu shows, outline and no fill. */
@Composable
private fun PillButton(text: String, icon: ImageVector, open: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.tap(onClick = onClick)
            .semantics { role = Role.Button }
            .height(48.tdp)
            .controlFill(primary = false, open)
            // The outline of the board is outside the 18 dp.
            .padding(horizontal = if (open) 20.tdp else 18.tdp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.tdp),
    ) {
        Icon(icon, 22.tdp, Colors.Text)
        BasicText(text, style = Type.Pill.sized(16), maxLines = 1)
    }
}

private fun Modifier.controlFill(primary: Boolean, open: Boolean) =
    when {
        open -> border(2.tdp, Colors.Selected, Corners.Full)
        primary -> background(Color.White, CircleShape)
        else -> background(Colors.IconButton, Corners.Full)
    }

/**
 * A menu of the player (TbPlayerMenu): above the buttons, at the right margin, 380 dp wide or as
 * wide as its longest line; [modifier] on its panel ([MenuHost]). Lines are 52 dp high and answer a
 * tap; the current one has the check mark and is semibold. More than [TOUCH_VISIBLE_LINES] lines
 * scroll under the finger, starting near the current one. A tap on the panel does not reach the
 * picture, so only a tap outside closes the menu.
 */
@Composable
internal fun BoxScope.TouchTrackMenu(
    title: String,
    lines: List<MenuLine>,
    modifier: Modifier = Modifier,
    footer: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.align(Alignment.BottomEnd)
            .padding(end = Margin, bottom = 84.tdp)
            .then(modifier)
            .widthIn(380.tdp, 820.bp)
            .width(IntrinsicSize.Max)
            .pointerInput(Unit) {}
            .semantics { contentDescription = title }
            .background(Colors.Menu, TouchCorners.Panel)
            .border(1.tdp, Colors.WindowBorder, TouchCorners.Panel)
            // The 1 dp border of the board is outside its padding.
            .padding(start = 13.tdp, top = 17.tdp, end = 13.tdp, bottom = 13.tdp),
        verticalArrangement = Arrangement.spacedBy(2.tdp),
    ) {
        BasicText(
            title,
            Modifier.padding(start = 16.tdp, bottom = 6.tdp),
            style = Type.MenuTitle.sized(22, 30),
        )
        val pitch = with(LocalDensity.current) { (LINE + 2).tdp.roundToPx() }
        val current = lines.indexOfFirst { it.selected }.coerceAtLeast(0)
        val first = (current - TOUCH_VISIBLE_LINES / 2).coerceAtLeast(0)
        Column(
            Modifier.heightIn(max = (TOUCH_VISIBLE_LINES * (LINE + 2) - 2).tdp)
                .verticalScroll(rememberScrollState(first * pitch)),
            verticalArrangement = Arrangement.spacedBy(2.tdp),
        ) {
            lines.forEach {
                MenuRow(
                    it.text,
                    it.onClick,
                    icon = Icons.Check.takeIf { _ -> it.selected },
                    detail = it.detail,
                    arrow = it.arrow,
                    selected = it.selected,
                )
            }
        }
        footer()
    }
}

/** Lines a menu shows before it scrolls, as on the TV. */
private const val TOUCH_VISIBLE_LINES = 7

/** Height of a menu line, dp. */
private const val LINE = 52

/** This style at a text size of a tablet board, dp, with its [line] height when it has one. */
private fun TextStyle.sized(size: Int, line: Int? = null) =
    copy(fontSize = size.tsp, lineHeight = line?.tsp ?: lineHeight)
