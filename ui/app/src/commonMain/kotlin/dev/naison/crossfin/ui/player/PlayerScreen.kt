package dev.naison.crossfin.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import coil3.compose.AsyncImage
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.IconButton
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.MenuDivider
import dev.naison.crossfin.ui.design.MenuPanel
import dev.naison.crossfin.ui.design.MenuRow
import dev.naison.crossfin.ui.design.MenuWidth
import dev.naison.crossfin.ui.design.NoScrollToFocus
import dev.naison.crossfin.ui.design.RingColors
import dev.naison.crossfin.ui.design.Spinner
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.ToastHost
import dev.naison.crossfin.ui.design.ToastPosition
import dev.naison.crossfin.ui.design.ToastState
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.enlarge
import dev.naison.crossfin.ui.design.focusClick
import dev.naison.crossfin.ui.design.focusRing
import dev.naison.crossfin.ui.design.positionText
import dev.naison.crossfin.ui.design.unavailable
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.back
import dev.naison.crossfin.ui.resources.play
import dev.naison.crossfin.ui.resources.player_audio
import dev.naison.crossfin.ui.resources.player_buffering
import dev.naison.crossfin.ui.resources.player_count
import dev.naison.crossfin.ui.resources.player_delay_ms
import dev.naison.crossfin.ui.resources.player_external
import dev.naison.crossfin.ui.resources.player_jump_back
import dev.naison.crossfin.ui.resources.player_jump_forward
import dev.naison.crossfin.ui.resources.player_next_episode
import dev.naison.crossfin.ui.resources.player_options
import dev.naison.crossfin.ui.resources.player_pause
import dev.naison.crossfin.ui.resources.player_previous_episode
import dev.naison.crossfin.ui.resources.player_subtitle_delay
import dev.naison.crossfin.ui.resources.player_subtitles
import dev.naison.crossfin.ui.resources.player_subtitles_off
import dev.naison.crossfin.ui.resources.season_episode
import dev.naison.crossfin.ui.resources.toast_cant_change_audio
import dev.naison.crossfin.ui.resources.toast_cant_load_subtitles
import dev.naison.crossfin.ui.resources.toast_previous_choice_kept
import dev.naison.crossfin.ui.resources.toast_previous_track_kept
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

/**
 * The player (boards PlPlaying, PlControls, PlayerPaused, PlFocusSubs, PlFilm, PlLoad2, PlBuffer,
 * MenuAudio, PlAudioMany, Menu1, PlSubsOff, PlSubsLong, PlToastTrack). Keys follow NavKeys and
 * NavWin: with nothing on screen, an arrow or OK only opens the controls, focus on Play/Pause.
 * [video]: the engine's picture, under everything else; [subtitles]: its subtitles, over the shades. No clock: the "Clock"
 * setting's default, "While browsing", leaves it out of the player (HandNew).
 */
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    actions: PlayerActions,
    video: @Composable () -> Unit = {},
    subtitles: @Composable () -> Unit = {},
) {
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = actions::back)
    val root = remember { FocusRequester() }
    val playPause = remember { FocusRequester() }
    val toasts = remember { ToastState() }
    val audioToast = ToastData(stringResource(Res.string.toast_cant_change_audio), stringResource(Res.string.toast_previous_track_kept))
    val subtitlesToast = ToastData(stringResource(Res.string.toast_cant_load_subtitles), stringResource(Res.string.toast_previous_choice_kept))
    LaunchedEffect(state.failedTrack) {
        val failed = state.failedTrack ?: return@LaunchedEffect
        toasts.show(if (failed == PlayerMenu.Audio) audioToast else subtitlesToast)
        actions.toastShown()
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Colors.Background)
            .onPreviewKeyEvent {
                if (it.type == KeyEventType.KeyDown) actions.onKey()
                false
            }
            .onKeyEvent {
                // Keys the controls did not use reach here; with nothing on screen they open the controls.
                if (state.controls || it.type != KeyEventType.KeyDown || it.key !in OPEN_KEYS) return@onKeyEvent false
                actions.showControls()
                true
            }
            .focusRequester(root)
            .focusable(),
    ) {
        video()
        // The subtitles are drawn over the shade of the controls, as on board PlControls.
        if (state.controls && !state.loading) Shades()
        subtitles()
        if (state.loading) {
            Loading(state, actions)
        } else {
            if (state.buffering) Buffering()
            if (state.controls) Controls(state, actions, playPause)
        }
        ToastHost(toasts, ToastPosition.Top)
    }
    LaunchedEffect(state.controls) {
        withFrameNanos { }
        if (state.controls) playPause.requestFocus() else root.requestFocus()
    }
}

private val OPEN_KEYS = setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight, Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/** Board PlLoad2: the item's picture under a dark veil, its titles and the spinner in the centre. */
@Composable
private fun BoxScope.Loading(state: PlayerUiState, actions: PlayerActions) {
    if (state.backdrop != null) {
        AsyncImage(state.backdrop, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    Box(Modifier.fillMaxSize().background(LOADING_VEIL))
    BackButton(actions)
    Column(Modifier.align(Alignment.Center).padding(horizontal = 96.bp), horizontalAlignment = Alignment.CenterHorizontally) {
        val title = state.title
        if (title != null) {
            BasicText(title.title, style = Type.DetailTitle.copy(textAlign = TextAlign.Center))
            val line = titleLine(title)
            if (line != null) BasicText(line, Modifier.padding(top = 10.bp), style = Type.PlayerLoadingLine, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spinner(Modifier.padding(top = if (title != null) 48.bp else 0.bp))
    }
}

/** Shades of the controls, top and bottom (board PlControls). */
@Composable
private fun BoxScope.Shades() {
    Box(Modifier.fillMaxWidth().height(260.bp).background(Brush.verticalGradient(listOf(TOP_SHADE, Color.Transparent))))
    Box(
        Modifier.align(Alignment.BottomStart).fillMaxWidth().height(640.bp)
            .background(Brush.verticalGradient(0f to Color.Transparent, 0.55f to BOTTOM_SHADE_MIDDLE, 1f to BOTTOM_SHADE)),
    )
}

/** Board PlBuffer. */
@Composable
private fun BoxScope.Buffering() {
    Box(Modifier.fillMaxSize().background(BUFFERING_VEIL))
    Spinner(Modifier.align(Alignment.Center), stringResource(Res.string.player_buffering))
}

@Composable
private fun BoxScope.BackButton(actions: PlayerActions) {
    IconButton(Icons.Back, stringResource(Res.string.back), actions::back, Modifier.offset(96.bp, 54.bp))
}

/** "S1 E6 · VI." for an episode, the year for a film. */
@Composable
private fun titleLine(title: PlayerTitle): String? = when {
    title.episodeName == null -> title.year?.toString()
    title.season != null && title.number != null -> "${stringResource(Res.string.season_episode, title.season, title.number)} · ${title.episodeName}"
    else -> title.episodeName
}

@Composable
private fun BoxScope.Controls(state: PlayerUiState, actions: PlayerActions, playPause: FocusRequester) {
    BackButton(actions)
    val title = state.title
    if (title != null) {
        Column(Modifier.offset(172.bp, 52.bp).widthIn(max = 1400.bp)) {
            BasicText(title.title, style = Type.PlayerTitle, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            titleLine(title)?.let { BasicText(it, style = Type.PlayerLine, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
    BasicText(positionText(state.position), Modifier.offset(96.bp, 874.bp), style = Type.PlayerTime)
    state.duration?.let {
        BasicText(
            positionText(it),
            Modifier.align(Alignment.TopEnd).offset(x = (-96).bp, y = 874.bp),
            style = Type.PlayerTime.copy(color = Colors.PlayerLine),
        )
    }
    ProgressBar(state.position, state.duration, Modifier.offset(96.bp, 911.bp).width(1728.bp))
    Row(
        Modifier.offset(y = 970.bp).fillMaxWidth().padding(horizontal = 96.bp)
            .focusProperties {
                // Left and Right stop at the ends of the row: the Back button is up, not left.
                onExit = { if (requestedFocusDirection == FocusDirection.Left || requestedFocusDirection == FocusDirection.Right) cancelFocusChange() }
            }
            .focusGroup(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.bp)) {
            if (state.episode) {
                CircleButton(stringResource(Res.string.player_previous_episode), actions::previous, enabled = state.previous != null) {
                    Icon(Icons.PreviousEpisode, 26.bp, it)
                }
            }
            val jump = PlaybackDefaults.JumpLength.inWholeSeconds.toInt()
            CircleButton(stringResource(Res.string.player_jump_back, jump), actions::jumpBack) {
                BasicText("−$jump", style = Type.PlayerJump.copy(color = it))
            }
            CircleButton(
                stringResource(if (state.playing) Res.string.player_pause else Res.string.play),
                actions::playPause,
                Modifier.focusRequester(playPause),
            ) {
                Icon(if (state.playing) Icons.Pause else Icons.PlayerPlay, 26.bp, it)
            }
            CircleButton(stringResource(Res.string.player_jump_forward, jump), actions::jumpForward) {
                BasicText("+$jump", style = Type.PlayerJump.copy(color = it))
            }
            if (state.episode) {
                CircleButton(stringResource(Res.string.player_next_episode), actions::next, enabled = state.next != null) {
                    Icon(Icons.NextEpisode, 26.bp, it)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.bp)) {
            PillButton(stringResource(Res.string.player_audio), Icons.Audio, state.menu == PlayerMenu.Audio) { actions.openMenu(PlayerMenu.Audio) }
            PillButton(stringResource(Res.string.player_subtitles), Icons.Subtitles, state.menu == PlayerMenu.Subtitles) {
                actions.openMenu(PlayerMenu.Subtitles)
            }
            // "Playback options" (PlMore2) opens nothing yet.
            CircleButton(stringResource(Res.string.player_options), actions::options) { Icon(Icons.Settings, 26.bp, it) }
        }
    }
    when (state.menu) {
        PlayerMenu.Audio -> AudioMenu(state, actions)
        PlayerMenu.Subtitles -> SubtitlesMenu(state, actions)
        null -> Unit
    }
}

/**
 * Progress bar of the player (board PlControls): the track, the played part in the focus gradient,
 * and the white knob at the playing position. It takes no focus: scrubbing is not built yet.
 */
@Composable
fun ProgressBar(position: Duration, duration: Duration?, modifier: Modifier = Modifier) {
    val fraction = if (duration == null || duration <= Duration.ZERO) 0f else (position / duration).toFloat().coerceIn(0f, 1f)
    Canvas(modifier.height(18.bp)) {
        val bar = 8.bp.toPx()
        val top = (size.height - bar) / 2
        val corner = CornerRadius(bar / 2)
        val played = size.width * fraction
        drawRoundRect(BAR_TRACK, Offset(0f, top), Size(size.width, bar), corner)
        if (played > 0f) {
            drawRoundRect(Brush.horizontalGradient(RingColors, 0f, played), Offset(0f, top), Size(played, bar), corner)
        }
        drawCircle(Color.White, 9.bp.toPx(), Offset(played, size.height / 2))
    }
}

/** Round button of the controls: icon, or the jump's text. Not focused: white at 14 %. */
@Composable
private fun CircleButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable (Color) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .unavailable(!enabled)
            .enlarge(focused, 1.06f)
            .focusClick(onClick, { focused = it }, enabled)
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .size(56.bp)
            .focusRing(focused, Corners.Full, ring = 4.bp)
            .background(if (focused) Colors.Text else Colors.IconButton, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        content(if (focused) Color.Black else Colors.Text)
    }
}

/** Audio and Subtitles. [open]: its menu shows (2 px outline, no fill). */
@Composable
private fun PillButton(text: String, icon: ImageVector, open: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val content = if (focused) Color.Black else Colors.Text
    Row(
        Modifier
            .enlarge(focused, 1.06f)
            .focusClick(onClick, { focused = it })
            .semantics { role = Role.Button }
            .height(56.bp)
            .focusRing(focused, Corners.Full, ring = 4.bp)
            .background(
                when {
                    focused -> Colors.Text
                    open -> Color.Transparent
                    else -> Colors.IconButton
                },
                Corners.Full,
            )
            .then(if (open && !focused) Modifier.border(2.bp, Colors.Selected, Corners.Full) else Modifier)
            .padding(horizontal = 24.bp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.bp),
    ) {
        Icon(icon, 26.bp, content)
        BasicText(text, style = Type.Pill.copy(color = content), maxLines = 1)
    }
}

/** Boards MenuAudio, PlAudioMany: wide when tracks have titles, so that long names show. */
@Composable
private fun BoxScope.AudioMenu(state: PlayerUiState, actions: PlayerActions) {
    val external = stringResource(Res.string.player_external)
    val rows = state.audio.map { option ->
        MenuLine(option.name, option.detail(external), option.index == state.audioIndex, enabled = true) { actions.chooseAudio(option.index) }
    }
    val width = if (state.audio.any { it.language != null }) MenuWidth.Wide else MenuWidth.Normal
    TrackMenu(stringResource(Res.string.player_audio), rows, width, Modifier.padding(end = 367.bp))
}

/** Boards Menu1, PlSubsOff, PlSubsLong. "Subtitle delay" is dimmed when subtitles are off; its panel is not built yet. */
@Composable
private fun BoxScope.SubtitlesMenu(state: PlayerUiState, actions: PlayerActions) {
    val external = stringResource(Res.string.player_external)
    val rows = listOf(MenuLine(stringResource(Res.string.player_subtitles_off), null, state.subtitleIndex == null, true) { actions.chooseSubtitle(null) }) +
        state.subtitles.map { option ->
            MenuLine(option.name, option.detail(external), option.index == state.subtitleIndex, true) { actions.chooseSubtitle(option.index) }
        }
    TrackMenu(stringResource(Res.string.player_subtitles), rows, MenuWidth.Normal, Modifier.padding(end = 164.bp)) {
        MenuDivider()
        MenuRow(
            stringResource(Res.string.player_subtitle_delay),
            {},
            detail = stringResource(Res.string.player_delay_ms, 0),
            arrow = true,
            enabled = state.subtitleIndex != null,
        )
    }
}

private fun TrackOption.detail(external: String) =
    listOfNotNull(language, format, external.takeIf { this.external }).joinToString(" · ").ifEmpty { null }

private class MenuLine(val text: String, val detail: String?, val selected: Boolean, val enabled: Boolean, val onClick: () -> Unit)

/**
 * Menu of tracks over the controls, 16 px above them. Focus starts on the selected line and stays in
 * the menu. More than [VISIBLE_LINES] lines scroll, with a bar and "18 of 45" after the title.
 */
@Composable
private fun BoxScope.TrackMenu(
    title: String,
    lines: List<MenuLine>,
    width: MenuWidth,
    modifier: Modifier,
    footer: @Composable ColumnScope.() -> Unit = {},
) {
    val selected = remember { FocusRequester() }
    var focusedLine by remember { mutableIntStateOf(lines.indexOfFirst { it.selected }.coerceAtLeast(0)) }
    val scrolls = lines.size > VISIBLE_LINES
    MenuPanel(
        title,
        modifier
            .align(Alignment.BottomEnd)
            .padding(bottom = 126.bp)
            .focusProperties { onExit = { cancelFocusChange() } }
            .focusGroup(),
        width,
        count = if (scrolls) stringResource(Res.string.player_count, focusedLine + 1, lines.size) else null,
    ) {
        @Composable
        fun ColumnScope.Lines() = lines.forEachIndexed { i, line ->
            MenuRow(
                line.text,
                line.onClick,
                Modifier
                    .then(if (line.selected) Modifier.focusRequester(selected) else Modifier)
                    .onFocusChanged { if (it.isFocused) focusedLine = i },
                icon = if (line.selected) Icons.Check else null,
                detail = line.detail,
                selected = line.selected,
                enabled = line.enabled,
            )
        }
        if (scrolls) {
            val scroll = rememberScrollState()
            val density = LocalDensity.current
            // The focused line stays in the middle of the list (board PlSubsLong).
            LaunchedEffect(focusedLine) {
                val pitch = with(density) { (64 + 4).bp.toPx() }
                val middle = with(density) { ((LIST_HEIGHT - 64) / 2).bp.toPx() }
                scroll.scrollTo((focusedLine * pitch - middle).toInt().coerceIn(0, scroll.maxValue))
            }
            Box(Modifier.fillMaxWidth().height(LIST_HEIGHT.bp)) {
                CompositionLocalProvider(LocalBringIntoViewSpec provides NoScrollToFocus) {
                    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(end = 14.bp), verticalArrangement = Arrangement.spacedBy(4.bp)) { Lines() }
                }
                ScrollBar(scroll, lines.size, Modifier.align(Alignment.TopEnd))
            }
        } else {
            Lines()
        }
        footer()
    }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        selected.requestFocus()
    }
}

@Composable
private fun ScrollBar(scroll: ScrollState, lines: Int, modifier: Modifier) {
    Canvas(modifier.width(4.bp).height(LIST_HEIGHT.bp)) {
        val corner = CornerRadius(size.width / 2)
        drawRoundRect(SCROLL_TRACK, cornerRadius = corner)
        val thumb = size.height * VISIBLE_LINES / lines
        val top = if (scroll.maxValue == 0) 0f else (size.height - thumb) * scroll.value / scroll.maxValue
        drawRoundRect(Colors.TextSecondary, Offset(0f, top), Size(size.width, thumb), corner)
    }
}

/** Lines a menu shows before it scrolls: 7 lines of 64 px with 4 px between them (board PlSubsLong). */
private const val VISIBLE_LINES = 7
private const val LIST_HEIGHT = 7 * 64 + 6 * 4

private val LOADING_VEIL = Color(0xAD000000)
private val BUFFERING_VEIL = Color(0x59000000)
private val TOP_SHADE = Color(0xCC000000)
private val BOTTOM_SHADE = Color(0xEB000000)
private val BOTTOM_SHADE_MIDDLE = Color(0xB0000000)
private val BAR_TRACK = Color(0x47FFFFFF)
private val SCROLL_TRACK = Color(0x24FFFFFF)
