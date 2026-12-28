package dev.naison.crossfin.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import coil3.compose.AsyncImage
import dev.naison.crossfin.core.MediaSegment
import dev.naison.crossfin.ui.design.AnPlay
import dev.naison.crossfin.ui.design.AnScrub
import dev.naison.crossfin.ui.design.Clock
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.EventToast
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.IconButton
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LocalDisplay
import dev.naison.crossfin.ui.design.LocalLeaving
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.LocalScreenShown
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.MenuDivider
import dev.naison.crossfin.ui.design.MenuPanel
import dev.naison.crossfin.ui.design.MenuRow
import dev.naison.crossfin.ui.design.MenuWidth
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.NoScrollToFocus
import dev.naison.crossfin.ui.design.ScreenMargin
import dev.naison.crossfin.ui.design.Spinner
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.ToastPosition
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.duringPlayback
import dev.naison.crossfin.ui.design.ease
import dev.naison.crossfin.ui.design.episodeLine
import dev.naison.crossfin.ui.design.isRepeat
import dev.naison.crossfin.ui.design.positionText
import dev.naison.crossfin.ui.design.rememberSlide
import dev.naison.crossfin.ui.design.slideTo
import dev.naison.crossfin.ui.design.withoutRing
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.back
import dev.naison.crossfin.ui.resources.play
import dev.naison.crossfin.ui.resources.player_audio
import dev.naison.crossfin.ui.resources.player_buffering
import dev.naison.crossfin.ui.resources.player_count
import dev.naison.crossfin.ui.resources.player_delay
import dev.naison.crossfin.ui.resources.player_delay_image
import dev.naison.crossfin.ui.resources.player_direct_play
import dev.naison.crossfin.ui.resources.player_external
import dev.naison.crossfin.ui.resources.player_jump_back
import dev.naison.crossfin.ui.resources.player_jump_forward
import dev.naison.crossfin.ui.resources.player_more_below
import dev.naison.crossfin.ui.resources.player_next_episode
import dev.naison.crossfin.ui.resources.player_options
import dev.naison.crossfin.ui.resources.player_pause
import dev.naison.crossfin.ui.resources.player_previous_episode
import dev.naison.crossfin.ui.resources.player_quality
import dev.naison.crossfin.ui.resources.player_quality_auto
import dev.naison.crossfin.ui.resources.player_speed
import dev.naison.crossfin.ui.resources.player_speed_normal
import dev.naison.crossfin.ui.resources.player_stats
import dev.naison.crossfin.ui.resources.player_stats_off
import dev.naison.crossfin.ui.resources.player_stats_on
import dev.naison.crossfin.ui.resources.player_subtitle_delay
import dev.naison.crossfin.ui.resources.player_subtitles
import dev.naison.crossfin.ui.resources.player_subtitles_off
import dev.naison.crossfin.ui.resources.toast_cant_change_audio
import dev.naison.crossfin.ui.resources.toast_cant_change_quality
import dev.naison.crossfin.ui.resources.toast_cant_load_subtitles
import dev.naison.crossfin.ui.resources.toast_previous_choice_kept
import dev.naison.crossfin.ui.resources.toast_previous_quality_kept
import dev.naison.crossfin.ui.resources.toast_previous_track_kept
import kotlin.time.Duration
import org.jetbrains.compose.resources.stringResource

/**
 * The player (boards PlPlaying, PlControls, PlayerPaused, PlFocusSubs, PlFilm, PlLoad2, PlBuffer,
 * the menus, scrubbing, chapters, Skip buttons, "Up next" cards, PlStill, PlStats, PlayerDelay).
 * Keys follow NavKeys and NavWin, with the owner's changes: with nothing on screen, Left or Right
 * only opens the controls with the focus on the progress bar, Up, Down or OK on Play/Pause; with a
 * Skip button or a card, OK is theirs and the other arrows open the controls. The remote's media
 * keys play, pause and jump, unless a menu is open. [position]: the playing position, read only
 * where it is drawn, as [skipFill] and [upNextFill]: the part gone of the time of the Skip button
 * and of the countdown of the "Up next" card. [video]: the engine's picture, under everything else;
 * [subtitles]: its subtitles, their line ending the given board px above the bottom.
 */
@Composable
fun PlayerScreen(
    state: PlayerUiState,
    actions: PlayerActions,
    position: () -> Duration = { Duration.ZERO },
    skipFill: () -> Float = { 0f },
    upNextFill: () -> Float = { 0f },
    video: @Composable () -> Unit = {},
    subtitles: @Composable (bottom: Int) -> Unit = {},
) {
    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        onBackCompleted = actions::back,
    )
    val root = remember { FocusRequester() }
    val playPause = remember { FocusRequester() }
    val bar = remember { FocusRequester() }
    val overlay = remember { FocusRequester() }
    // The row under the controls that has the focus (PlayerRow), and the scroll of the tablet's
    // rows.
    var openRow by remember { mutableStateOf<Int?>(null) }
    val rowsScroll = remember { RowsScroll() }
    // An arrow held with nothing on screen opens the controls once; its repeats do nothing
    // (NavKeys).
    var heldKey by remember { mutableStateOf<Key?>(null) }
    // Left or Right opened the controls: the progress bar takes the focus.
    var openedOnBar by remember { mutableStateOf(false) }
    // The menu shown before this composition, when it changed: Back from it focuses its line or
    // button.
    val shownMenu = remember { arrayOf(state.menu) }
    val menuBefore = shownMenu[0].takeIf { it != state.menu }
    SideEffect { shownMenu[0] = state.menu }
    val toastTexts =
        mapOf(
            PlayerMenu.Audio to
                ToastData(
                    stringResource(Res.string.toast_cant_change_audio),
                    stringResource(Res.string.toast_previous_track_kept),
                ),
            PlayerMenu.Subtitles to
                ToastData(
                    stringResource(Res.string.toast_cant_load_subtitles),
                    stringResource(Res.string.toast_previous_choice_kept),
                ),
            PlayerMenu.Quality to
                ToastData(
                    stringResource(Res.string.toast_cant_change_quality),
                    stringResource(Res.string.toast_previous_quality_kept),
                ),
        )
    val card = state.upNext
    val motion = LocalMotion.current
    // Each time the controls show: the long title scrolls again from its start. Counted in
    // composition, so that the title starts from its start in the first frame; a composition thrown
    // away can only skip a number, which does no harm: any new number is a new showing.
    val shows = remember { intArrayOf(0) }
    val show = remember(state.controls) { if (state.controls) ++shows[0] else shows[0] }
    val spare = remember { FocusRequester() }
    val fullScreen = state.stillWatching != null || card?.full == true
    // A phone or a tablet (PlayerTouch.kt): gestures and taps, and nothing takes the focus.
    val touch = LocalTouch.current
    val rowsShown = state.controls && (if (touch) rowsScroll.open else openRow != null)
    LaunchedEffect(rowsShown) { actions.rowsShown(rowsShown) }
    Box(
        Modifier.fillMaxSize()
            .background(Colors.Background)
            .then(if (touch) Modifier.touchIsActivity(actions) else Modifier)
            .onPreviewKeyEvent {
                val media = MEDIA_KEYS[it.key]
                if (media != null) {
                    if (it.type == KeyEventType.KeyDown) {
                        actions.onKey()
                        // Once per press, as the +10 and −10 buttons. A pending scrub jump would
                        // undo a jump.
                        if (
                            !it.isRepeat() &&
                                !state.loading &&
                                !fullScreen &&
                                state.menu == null &&
                                state.scrub == null
                        )
                            media(actions)
                    }
                    // Not left to the system, which would send it to another app's media session.
                    return@onPreviewKeyEvent true
                }
                if (it.type == KeyEventType.KeyUp && it.key == heldKey) {
                    heldKey = null
                    return@onPreviewKeyEvent true
                }
                if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (it.key == heldKey) return@onPreviewKeyEvent true
                if (it.key == Key.Back && !it.isRepeat()) actions.backDown()
                actions.onKey()
                false
            }
            .onKeyEvent {
                // Keys the controls did not use reach here; with nothing on screen they open the
                // controls.
                // By touch a tap shows the controls, not a key.
                if (
                    touch ||
                        state.controls ||
                        fullScreen ||
                        it.type != KeyEventType.KeyDown ||
                        it.key !in OPEN_KEYS
                )
                    return@onKeyEvent false
                // Left and Right move between the buttons of the "Up next" card.
                val leftOrRight = it.key == Key.DirectionLeft || it.key == Key.DirectionRight
                if (card != null && leftOrRight) return@onKeyEvent false
                openedOnBar = leftOrRight
                actions.showControls()
                heldKey = it.key
                true
            },
    ) {
        // Holds the focus while nothing else takes it. Not a parent of the controls: Compose turns
        // Back into a focus exit to the nearest focusable parent, which took the focus from the
        // buttons and kept Back from reaching the back handler.
        Box(Modifier.fillMaxSize().focusRequester(root).withoutRing().focusable())
        video()
        // The video fades in over the loading screen (AnPlayNorm): the loading screen fades out
        // over the video.
        val loading =
            rememberPresence(
                state.takeIf { it.loading },
                null,
                ease<Float>(AnPlay.NORMAL).takeIf { motion == Motion.Normal },
            )
        loading.value?.let {
            Box(
                Modifier.fillMaxSize()
                    .then(
                        if (loading.leaving) Modifier.graphicsLayer { alpha = loading.progress }
                        else Modifier,
                    )
                    .goingAway(loading.leaving, root),
            ) {
                Loading(it.backdrop, it.title, actions)
            }
        }
        when {
            state.loading -> Unit
            state.stillWatching != null -> StillWatchingCard(state.stillWatching, actions, overlay)
            card != null && card.full -> FullUpNext(card, upNextFill, actions, overlay)
            else -> {
                val controls = rememberControlsPresence(state.takeIf { it.controls })
                // The controls but the subtitle delay panel and its shade: they go when it opens as
                // when they hide (HandNew9).
                val main =
                    rememberControlsPresence(
                        state.takeIf { it.controls && it.menu != PlayerMenu.SubtitleDelay },
                    )
                val delayShade =
                    rememberControlsPresence(
                        Unit.takeIf { state.controls && state.menu == PlayerMenu.SubtitleDelay },
                    )
                val shown = controls.value
                val delayShown = shown?.menu == PlayerMenu.SubtitleDelay
                // The place of the rows while the controls go.
                val rowAtHide = remember { arrayOfNulls<Int>(1) }
                SideEffect { if (state.controls) rowAtHide[0] = openRow }
                val rows = playerRows(state)
                val row =
                    (if (state.controls) openRow else rowAtHide[0])?.takeIf { it in rows.indices }
                // The guests and the cast take the place of the subtitles.
                val onPeople = row != null && rows[row] != PlayerRow.Chapters
                val rowsCover = shown != null && (if (touch) rowsScroll.open else onPeople)
                if (main.value != null) Shades(main, touch)
                if (delayShade.value != null)
                    BottomShade(
                        DELAY_SHADE,
                        Modifier.controlsLayer(delayShade, top = false, cheap = true),
                    )
                if (!state.controls && (state.skip != null || card != null)) BottomShade(CARD_SHADE)
                // The subtitles are drawn over the shade of the controls (PlControls), hidden by
                // the preview pictures (ScrubB) until these have gone. At Normal, while the
                // controls move, they stay laid out at their raised place and move with the
                // controls in their layer: no new layout per frame. At rest they are laid out where
                // they are, with no layer: an Android view in a moved layer is drawn again at each
                // frame. Their place follows the state, not what is drawn, so that it changes in
                // the frame where the move starts or ends. At Minimal they go up when the controls
                // appear and down once they have gone (AnOsdMin).
                val low = subtitleBottom(state.subtitleLook.position)
                val raised =
                    maxOf(
                        low,
                        when {
                            touch && !delayShown -> playerPlaces.subtitles
                            row != null && !delayShown ->
                                PlaybackDefaults.SUBTITLE_BOTTOM_RAISED + rowScroll(rows, 0)
                            else -> PlaybackDefaults.SUBTITLE_BOTTOM_RAISED
                        },
                    )
                val target = if (state.controls) 1f else 0f
                val moving by remember(target) { derivedStateOf { controls.progress != target } }
                val slides = motion == Motion.Normal && moving
                val up = if (motion == Motion.Normal) slides || state.controls else shown != null
                Box(
                    Modifier.fillMaxSize()
                        .alpha(if (shown?.scrub != null || rowsCover) 0f else 1f)
                        .then(
                            if (slides) {
                                Modifier.graphicsLayer {
                                    translationY =
                                        (1 - controls.progress) * (raised - low).bp.toPx()
                                }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    subtitles(if (up) raised else low)
                }
                // Over the subtitles, whose Android view would keep the touches from it.
                if (touch) TouchGestures(state, actions)
                if (state.buffering) Buffering()
                // Under the menus: a tall menu (Speed, Subtitles) reaches the top right.
                state.stats?.let { StatsPanel(it) }
                main.value?.let { mainShown ->
                    Box(Modifier.fillMaxSize().goingAway(main.leaving, root)) {
                        if (touch) {
                            TouchControls(mainShown, actions, position, show, main, rowsScroll)
                        } else {
                            Controls(
                                mainShown,
                                actions,
                                position,
                                playPause,
                                bar,
                                row,
                                menuBefore,
                                show,
                                main,
                            ) {
                                openRow = it
                            }
                        }
                    }
                }
                if (LocalPhone.current) PhoneMenuShade(state, actions)
                MenuHost(state.menu.takeIf { state.controls }, root) { menu, layer ->
                    when (menu) {
                        PlayerMenu.Audio -> AudioMenu(state.audio, state.audioIndex, actions, layer)
                        PlayerMenu.Subtitles ->
                            SubtitlesMenu(
                                state.subtitles,
                                state.subtitleIndex,
                                state.delayLine,
                                state.subtitleDelay,
                                actions,
                                layer,
                            )
                        PlayerMenu.Options ->
                            OptionsMenu(
                                state.speed,
                                state.quality,
                                state.stats != null,
                                actions,
                                menuBefore,
                                layer,
                            )
                        PlayerMenu.Speed -> SpeedMenu(state.speed, actions, layer)
                        PlayerMenu.Quality ->
                            QualityMenu(
                                state.quality,
                                state.sourceBitrate,
                                state.directPlay,
                                actions,
                                layer,
                            )
                        PlayerMenu.SubtitleDelay ->
                            DelayPanel(
                                state.subtitleDelay,
                                state.subtitleLoading,
                                actions,
                                stringResource(
                                    Res.string.player_delay,
                                    delayText(state.subtitleDelay),
                                ),
                                layer,
                            )
                    }
                }
                // Drawn after the controls and the menus, so above them (owner's rule); while the
                // controls show they keep the focus.
                val skip = rememberOverlayPresence(state.skip)
                skip.value?.let {
                    OverlayBox(skip, root, focusable = !state.controls) {
                        SkipButtonView(
                            it,
                            skipFill,
                            actions::skip,
                            if (skip.leaving) spare else overlay,
                        )
                    }
                }
                val smallCard = rememberOverlayPresence(card.takeIf { state.skip == null })
                smallCard.value?.let {
                    OverlayBox(smallCard, root, focusable = !state.controls) {
                        UpNextCard(
                            it,
                            upNextFill,
                            actions,
                            if (smallCard.leaving) spare else overlay,
                        )
                    }
                }
            }
        }
        EventToast(state.failedTrack, toastTexts::get, actions::toastShown, ToastPosition.Top)
    }
    // The effects below wait for a frame, then give the focus by the state of that frame.
    val latest by rememberUpdatedState(state)
    fun hasOverlay() = latest.skip != null || latest.upNext != null || latest.stillWatching != null
    LaunchedEffect(state.controls) {
        if (touch) return@LaunchedEffect
        withFrameNanos {}
        when {
            latest.controls ->
                when {
                    latest.scrub != null || openedOnBar -> bar.requestFocus()
                    latest.menu == null -> playPause.requestFocus()
                }
            hasOverlay() -> overlay.requestFocus()
            else -> root.requestFocus()
        }
    }
    // A Skip button or a card that shows takes the focus, unless the controls have it.
    LaunchedEffect(state.skip?.kind, card?.episode?.id, card?.full, state.stillWatching != null) {
        if (touch) return@LaunchedEffect
        withFrameNanos {}
        if (!latest.controls) if (hasOverlay()) overlay.requestFocus() else root.requestFocus()
    }
}

/** The remote's media keys; fast forward and rewind do what +10 and −10 do. */
private val MEDIA_KEYS =
    mapOf<Key, PlayerActions.() -> Unit>(
        Key.MediaPlayPause to { playPause() },
        Key.MediaPlay to { resume() },
        Key.MediaPause to { pause() },
        Key.MediaFastForward to { jumpForward() },
        Key.MediaRewind to { jumpBack() },
    )

private val OPEN_KEYS =
    setOf(
        Key.DirectionUp,
        Key.DirectionDown,
        Key.DirectionLeft,
        Key.DirectionRight,
        Key.DirectionCenter,
        Key.Enter,
        Key.NumPadEnter,
    )

/**
 * Board PlLoad2: the item's picture under a dark veil, its titles and the spinner in the centre.
 */
@Composable
private fun BoxScope.Loading(backdrop: String?, title: PlayerTitle?, actions: PlayerActions) {
    if (backdrop != null) {
        AsyncImage(backdrop, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
    Box(Modifier.fillMaxSize().background(Colors.PlayerLoadingVeil))
    BackButton(actions)
    Column(
        Modifier.align(Alignment.Center).padding(horizontal = ScreenMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (title != null) {
            BasicText(title.title, style = Type.DetailTitle.copy(textAlign = TextAlign.Center))
            val line = titleLine(title)
            if (line != null)
                BasicText(
                    line,
                    Modifier.padding(top = 10.bp),
                    style = Type.PlayerLoadingLine,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
        }
        Spinner(Modifier.padding(top = if (title != null) 48.bp else 0.bp))
    }
}

/**
 * Shades of the controls, top and bottom (board PlControls), each with its part of the [controls].
 * [touch]: at the heights of [playerPlaces].
 */
@Composable
private fun BoxScope.Shades(controls: Presence<*>, touch: Boolean) {
    Box(
        Modifier.fillMaxWidth()
            .height(if (touch) playerPlaces.topShade else 260.bp)
            .controlsLayer(controls, top = true, cheap = true)
            .background(Brush.verticalGradient(listOf(Colors.PlayerTopShade, Color.Transparent))),
    )
    BottomShade(
        CONTROLS_SHADE,
        Modifier.controlsLayer(controls, top = false, cheap = true),
        if (touch) playerPlaces.bottomShade else 640.bp,
    )
}

/** Board PlBuffer. */
@Composable
private fun BoxScope.Buffering() {
    Box(Modifier.fillMaxSize().background(Colors.PlayerBufferingVeil))
    Spinner(Modifier.align(Alignment.Center), stringResource(Res.string.player_buffering))
}

@Composable
private fun BoxScope.BackButton(actions: PlayerActions) {
    if (LocalTouch.current) return TouchPlayerBack(actions)
    IconButton(
        Icons.Back,
        stringResource(Res.string.back),
        actions::leavePlayer,
        Modifier.offset(96.bp, 54.bp),
    )
}

/** "S1 E6 · VI." for an episode, the year for a film. */
@Composable
internal fun titleLine(title: PlayerTitle): String? =
    if (title.episodeName == null && title.number == null) title.year?.toString()
    else episodeLine(title.season, title.number, title.episodeName)

/**
 * The controls (PlControls). Up from the buttons goes to the progress bar, where Left and Right
 * scrub (HandScrub): the row of preview pictures replaces the buttons. Down from the buttons, or OK
 * on the arrow, goes to the first of the rows under them, and the page scrolls (PlayerChapters,
 * PlGuests, PlCast). [openRow]: the row that has the focus. [menuBefore]: the menu Back came from,
 * whose line or button takes the focus. [show]: which showing of the controls this is; [presence]:
 * how far they show, for their top and bottom parts (AnOsdMin, AnOsdNorm).
 */
@Composable
private fun BoxScope.Controls(
    state: PlayerUiState,
    actions: PlayerActions,
    position: () -> Duration,
    playPause: FocusRequester,
    bar: FocusRequester,
    openRow: Int?,
    menuBefore: PlayerMenu?,
    show: Int,
    presence: Presence<*>,
    onRow: (Int?) -> Unit,
) {
    val audio = remember { FocusRequester() }
    val subtitles = remember { FocusRequester() }
    val options = remember { FocusRequester() }
    LaunchedEffect(state.menu) {
        if (state.menu != null) return@LaunchedEffect
        withFrameNanos {}
        when (menuBefore) {
            PlayerMenu.Audio -> audio.requestFocus()
            PlayerMenu.Subtitles -> subtitles.requestFocus()
            PlayerMenu.Options -> options.requestFocus()
            PlayerMenu.Speed,
            PlayerMenu.Quality,
            PlayerMenu.SubtitleDelay,
            null -> Unit
        }
    }
    val page = rememberSlide(always = true)
    // On the guests and the cast, the controls have left the screen and the video is dimmed; with
    // the focus on the chapters they stay.
    val rows = playerRows(state)
    val controlsScroll =
        if (rows.firstOrNull() != PlayerRow.Chapters) 0f
        else with(LocalDensity.current) { rowScroll(rows, 0).bp.toPx() }
    val rowsAlone = { page.share { it < -controlsScroll - 1f } }
    if (rows.any { it != PlayerRow.Chapters })
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    alpha = rowsAlone() * presence.progress
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .background(Colors.PlayerRowsVeil),
        )
    // The top part: everything above 260 px, the height of its shade.
    Box(Modifier.fillMaxWidth().height(260.bp).controlsLayer(presence, top = true)) {
        BackButton(actions)
        val title = state.title
        if (title != null) {
            Column(Modifier.offset(172.bp, 52.bp).widthIn(max = 1400.bp)) {
                PlayerTitleText(title.title, Type.PlayerTitle, show)
                titleLine(title)?.let {
                    BasicText(
                        it,
                        style = Type.PlayerLine,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        // Settings › Display › "Clock": During playback or Always (PlClock).
        if (LocalDisplay.current.clock.duringPlayback) {
            Box(
                Modifier.align(Alignment.TopEnd)
                    .padding(top = 54.bp, end = ScreenMargin)
                    .height(56.bp),
                contentAlignment = Alignment.Center,
            ) {
                Clock()
            }
        }
    }
    // The bottom part: its layer holds everything below BOTTOM_TOP px (the highest is the chapter
    // name above the preview pictures), or the whole screen with a row open; its content is laid
    // out on the whole screen.
    val requesters = remember(rows) { rows.map { FocusRequester() } }
    Box(
        Modifier.align(Alignment.BottomStart)
            .fillMaxWidth()
            .height((if (openRow != null) 1080 else 1080 - BOTTOM_TOP).bp)
            .controlsLayer(presence, top = false),
    ) {
        Box(
            Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true)
                .fillMaxWidth()
                .height(1080.bp)
                .fadedUnderTitles(130.bp, 48.bp) { rowsAlone() > 0f }
                .slideTo(page) { -(openRow?.let { rowScroll(rows, it) } ?: 0).bp.toPx() },
        ) {
            ControlsBottom(
                state,
                actions,
                position,
                playPause,
                bar,
                { 1f - rowsAlone() },
                requesters.firstOrNull(),
                audio,
                subtitles,
                options,
            )
            if (rows.isNotEmpty() && state.scrub == null && state.menu == null) {
                // Below the screen until one of them has the focus; they stay there so that Down
                // from the buttons finds them.
                FocusedRows(
                    rows,
                    state,
                    position,
                    actions,
                    requesters,
                    onRow,
                    Modifier.graphicsLayer { alpha = page.share { it < 0f } },
                )
            }
        }
    }
}

private const val BOTTOM_TOP = 500

/**
 * The bottom part of the controls: the bar, the times, the buttons or the preview pictures.
 * [restAlpha]: of the bar at rest and of the buttons, which the rows under them hide. [below]: the
 * first of these rows, null without.
 */
@Composable
private fun BoxScope.ControlsBottom(
    state: PlayerUiState,
    actions: PlayerActions,
    position: () -> Duration,
    playPause: FocusRequester,
    bar: FocusRequester,
    restAlpha: () -> Float,
    below: FocusRequester?,
    audio: FocusRequester,
    subtitles: FocusRequester,
    options: FocusRequester,
) {
    val motion = LocalMotion.current
    val scrub = state.scrub
    val rest = Modifier.graphicsLayer { alpha = restAlpha() }
    val barTop = if (scrub != null) SCRUB_BAR_TOP else REST_BAR_TOP
    val trickplay = state.trickplay
    val interval = trickplay?.interval ?: PlayerViewModel.SCRUB_STEPS.first()
    val scrubTime = scrub?.let { interval * it.index }
    // AnScrubNorm: the buttons fade out; the picture row fades in and rises; everything below 910
    // px, the bar and the times, fades out at its place at rest and in at its place while
    // scrubbing. The end is the reverse. Without preview pictures (ScrubBNone, no board),
    // everything changes at once.
    val scrubSpec =
        ease<Float>(AnScrub.NORMAL).takeIf { motion == Motion.Normal && trickplay != null }
    val row = rememberPresence(scrub.takeIf { trickplay != null }, scrubSpec, scrubSpec)
    val buttons = rememberPresence(Unit.takeIf { scrub == null }, scrubSpec, scrubSpec)
    val rowShown = row.value
    if (rowShown != null && trickplay != null) {
        val rise =
            if (scrubSpec == null) Modifier
            else
                Modifier.graphicsLayer {
                    alpha = row.progress
                    translationY = (1 - row.progress) * AnScrub.NORMAL_RISE.bp.toPx()
                }
        Box(Modifier.fillMaxSize().then(rise)) {
            ScrubRow(trickplay, rowShown, chapterAt(state.chapters, interval * rowShown.index))
        }
    }
    if (scrub != null && scrubTime != null && trickplay == null)
        ScrubTexts(scrubTime, chapterAt(state.chapters, scrubTime))
    var barFocused by remember { mutableStateOf(false) }
    val chapterStarts = remember(state.chapters) { state.chapters.map { it.start } }
    // The bar and the times at the place they leave, under the bar that has the focus.
    if (scrub != null && buttons.leaving) {
        BarAndTimes(
            state.duration,
            state.segments,
            position,
            REST_BAR_TOP,
            chapterStarts,
            null,
            barFocused,
            Modifier.graphicsLayer { alpha = buttons.progress },
        )
    }
    if (scrub == null && row.leaving && rowShown != null) {
        BarAndTimes(
            state.duration,
            state.segments,
            position,
            SCRUB_BAR_TOP,
            chapterStarts,
            interval * rowShown.index,
            barFocused,
            Modifier.graphicsLayer { alpha = row.progress },
        )
    }
    BarAndTimes(
        state.duration,
        state.segments,
        position,
        barTop,
        chapterStarts,
        scrubTime,
        barFocused,
        if (scrubSpec == null) rest
        else rest.graphicsLayer { alpha = if (scrub != null) row.progress else buttons.progress },
        Modifier.focusRequester(bar)
            .withoutRing()
            .onFocusChanged { barFocused = it.isFocused }
            .onLeftRight(actions::scrub, actions::scrubReleased)
            .focusable(),
    )
    if (buttons.value != null)
        ButtonsRow(
            Modifier.offset(y = 970.bp)
                .fillMaxWidth()
                .then(rest)
                .then(
                    if (scrubSpec == null) Modifier
                    else Modifier.graphicsLayer { alpha = buttons.progress },
                )
                .goingAway(buttons.leaving, bar)
                .padding(horizontal = ScreenMargin)
                .focusProperties {
                    // Left and Right stop at the ends of the row; Down goes to the first row under
                    // the controls, also from above the end of a short one.
                    onExit = {
                        when (requestedFocusDirection) {
                            FocusDirection.Left,
                            FocusDirection.Right -> cancelFocusChange()
                            FocusDirection.Down -> if (state.menu == null) below?.requestFocus()
                            else -> Unit
                        }
                    }
                }
                .focusGroup(),
            middle =
                below?.let {
                    {
                        CircleButton(
                            stringResource(Res.string.player_more_below),
                            { it.requestFocus() },
                        ) { color ->
                            Icon(Icons.ArrowDown, 26.bp, color)
                        }
                    }
                },
            end = {
                Row(horizontalArrangement = Arrangement.spacedBy(12.bp)) {
                    PillButton(
                        stringResource(Res.string.player_audio),
                        Icons.Audio,
                        state.menu == PlayerMenu.Audio,
                        Modifier.focusRequester(audio),
                    ) {
                        actions.openMenu(PlayerMenu.Audio)
                    }
                    PillButton(
                        stringResource(Res.string.player_subtitles),
                        Icons.Subtitles,
                        state.menu == PlayerMenu.Subtitles,
                        Modifier.focusRequester(subtitles),
                    ) {
                        actions.openMenu(PlayerMenu.Subtitles)
                    }
                    val optionsOpen =
                        state.menu == PlayerMenu.Options ||
                            state.menu == PlayerMenu.Speed ||
                            state.menu == PlayerMenu.Quality
                    CircleButton(
                        stringResource(Res.string.player_options),
                        { actions.openMenu(PlayerMenu.Options) },
                        Modifier.focusRequester(options),
                        open = optionsOpen,
                    ) {
                        Icon(Icons.Settings, 26.bp, it)
                    }
                }
            },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.bp)) {
                if (state.episode) {
                    CircleButton(
                        stringResource(Res.string.player_previous_episode),
                        actions::previous,
                        enabled = state.previous != null,
                    ) {
                        Icon(Icons.PreviousEpisode, 26.bp, it)
                    }
                }
                val jump = state.jump.inWholeSeconds.toInt()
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
                CircleButton(
                    stringResource(Res.string.player_jump_forward, jump),
                    actions::jumpForward,
                ) {
                    BasicText("+$jump", style = Type.PlayerJump.copy(color = it))
                }
                if (state.episode) {
                    CircleButton(
                        stringResource(Res.string.player_next_episode),
                        actions::next,
                        enabled = state.next != null,
                    ) {
                        Icon(Icons.NextEpisode, 26.bp, it)
                    }
                }
            }
        }
}

/**
 * The progress bar, its top [top] board px from the top of the screen, and the times above its
 * ends. [modifier]: on the whole, which reaches [KNOB_GLOW] px above and below so that the glow of
 * the focus knob is not cut while it fades. [bar]: on the bar.
 */
@Composable
private fun BarAndTimes(
    duration: Duration?,
    segments: List<MediaSegment>,
    position: () -> Duration,
    top: Int,
    chapters: List<Duration>,
    scrubTime: Duration?,
    focused: Boolean,
    modifier: Modifier,
    bar: Modifier = Modifier,
) {
    Box(
        Modifier.offset(y = (top - 42 - KNOB_GLOW).bp)
            .fillMaxWidth()
            .then(modifier)
            .padding(vertical = KNOB_GLOW.bp),
    ) {
        PositionText(position, Modifier.offset(x = ScreenMargin))
        duration?.let {
            RemainingText(
                position,
                it,
                Type.PlayerTime,
                Modifier.align(Alignment.TopEnd).offset(x = (-96).bp),
            )
        }
        Box(Modifier.offset(96.bp, 42.bp).width(1728.bp).then(bar)) {
            PlayingBar(position, duration, segments, chapters, scrubTime, focused)
        }
    }
}

/** The bar's top (PlControls), then while scrubbing (ScrubB). */
private const val REST_BAR_TOP = 916
private const val SCRUB_BAR_TOP = 976

/** The focus knob's glow (36 px) and its half height beyond the bar. */
private const val KNOB_GLOW = 64

/** The playing position as text; only this text redraws as the position moves. */
@Composable
private fun PositionText(position: () -> Duration, modifier: Modifier) {
    BasicText(positionText(position()), modifier, style = Type.PlayerTime)
}

/** The bar, which alone redraws as the position moves. */
@Composable
private fun PlayingBar(
    position: () -> Duration,
    duration: Duration?,
    segments: List<MediaSegment>,
    chapters: List<Duration>,
    scrub: Duration?,
    focused: Boolean,
) {
    ProgressBar(position(), duration, Modifier, segments, chapters, scrub, focused)
}

/**
 * Bottom shade under the controls (PlControls), a Skip button, a card (PlayerSkip, PlEnd2a) or the
 * subtitle delay panel (PlayerDelay): black, [bottom] at the bottom.
 */
@Composable
private fun BoxScope.BottomShade(
    bottom: Float,
    modifier: Modifier = Modifier,
    height: Dp = 640.bp,
) {
    Box(
        Modifier.align(Alignment.BottomStart)
            .fillMaxWidth()
            .height(height)
            .then(modifier)
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.55f to Color.Black.copy(alpha = bottom * 0.75f),
                    1f to Color.Black.copy(alpha = bottom),
                ),
            ),
    )
}

private const val CONTROLS_SHADE = 0xEB / 255f
private const val CARD_SHADE = 0.5f
private const val DELAY_SHADE = 0.55f

/**
 * Round button of the controls: icon, or the jump's text. Not focused: white at 14 %; [open]: its
 * menu shows.
 */
@Composable
private fun CircleButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    open: Boolean = false,
    content: @Composable (Color) -> Unit,
) =
    PlayerButton(
        onClick,
        modifier.semantics { contentDescription = label },
        height = 56,
        padding = null,
        rest = if (open) Color.Transparent else Colors.IconButton,
        outline = if (open) Colors.Selected else null,
        enabled = enabled,
    ) {
        content(it)
    }

/** Audio, Subtitles. [open]: its menu shows (2 px outline, no fill). */
@Composable
private fun PillButton(
    text: String,
    icon: ImageVector,
    open: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) =
    PlayerButton(
        onClick,
        modifier,
        height = 56,
        padding = 24,
        rest = if (open) Color.Transparent else Colors.IconButton,
        outline = if (open) Colors.Selected else null,
    ) { content ->
        Icon(icon, 26.bp, content)
        Box(Modifier.width(12.bp))
        BasicText(text, style = Type.Pill.copy(color = content), maxLines = 1)
    }

/**
 * Boards MenuAudio, PlAudioMany, PlAudioLongFormat: as wide as its longest line, its right edge on
 * its button.
 */
@Composable
private fun BoxScope.AudioMenu(
    audio: List<TrackOption>,
    audioIndex: Int?,
    actions: PlayerActions,
    modifier: Modifier,
) {
    val external = stringResource(Res.string.player_external)
    val rows = audio.map { option ->
        MenuLine(option.name, option.detail(external), option.index == audioIndex) {
            actions.chooseAudio(option.index)
        }
    }
    TrackMenu(
        stringResource(Res.string.player_audio),
        rows,
        MenuWidth.Fit,
        Modifier.padding(end = 356.bp),
        modifier,
    )
}

/**
 * Boards Menu1, PlSubsOff, PlSubsLong, PlSubsNoDelay; as wide as its longest line (HandNew14).
 * "Subtitle delay" opens its panel (PlayerDelay); dimmed without subtitles or with subtitles the
 * server draws, and with its reason for a picture track.
 */
@Composable
private fun BoxScope.SubtitlesMenu(
    subtitles: List<TrackOption>,
    subtitleIndex: Int?,
    delayLine: DelayLine,
    subtitleDelay: Duration,
    actions: PlayerActions,
    modifier: Modifier,
) {
    val external = stringResource(Res.string.player_external)
    val rows =
        listOf(
            MenuLine(stringResource(Res.string.player_subtitles_off), null, subtitleIndex == null) {
                actions.chooseSubtitle(null)
            },
        ) +
            subtitles.map { option ->
                MenuLine(option.name, option.detail(external), option.index == subtitleIndex) {
                    actions.chooseSubtitle(option.index)
                }
            }
    TrackMenu(
        stringResource(Res.string.player_subtitles),
        rows,
        MenuWidth.Fit,
        Modifier.padding(end = 164.bp),
        modifier,
    ) {
        MenuDivider()
        if (delayLine == DelayLine.ImageSize) {
            ImageDelayLine()
        } else {
            MenuRow(
                stringResource(Res.string.player_subtitle_delay),
                { actions.openMenu(PlayerMenu.SubtitleDelay) },
                detail = stringResource(Res.string.player_delay, delayText(subtitleDelay)),
                arrow = true,
                enabled = delayLine == DelayLine.Usable,
            )
        }
    }
}

/**
 * Board PlSubsNoDelay: the delay line of a picture track, which focus skips; the reason under its
 * name.
 */
@Composable
private fun ImageDelayLine() {
    Row(
        Modifier.semantics(mergeDescendants = true) { disabled() }
            .fillMaxWidth()
            .height(84.bp)
            .padding(horizontal = 20.bp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.bp),
    ) {
        Box(Modifier.width(24.bp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.bp)) {
            BasicText(
                stringResource(Res.string.player_subtitle_delay),
                style = Type.MenuRow.copy(color = Colors.MenuDimmed),
                maxLines = 1,
                softWrap = false,
            )
            BasicText(
                stringResource(Res.string.player_delay_image),
                style = Type.MenuDetail.copy(color = Colors.MenuDimmed),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Board PlMore2: the gear's menu. Back from the Speed or Quality list focuses its line
 * ([menuBefore]).
 */
@Composable
private fun BoxScope.OptionsMenu(
    speed: Float,
    quality: Int?,
    stats: Boolean,
    actions: PlayerActions,
    menuBefore: PlayerMenu?,
    modifier: Modifier,
) {
    val units = units()
    val rows =
        listOf(
            MenuLine(
                stringResource(Res.string.player_speed),
                units.speed(speed),
                false,
                arrow = true,
            ) {
                actions.openMenu(PlayerMenu.Speed)
            },
            MenuLine(
                stringResource(Res.string.player_quality),
                quality?.let(units::bitrate) ?: stringResource(Res.string.player_quality_auto),
                false,
                arrow = true,
            ) {
                actions.openMenu(PlayerMenu.Quality)
            },
            MenuLine(
                stringResource(Res.string.player_stats),
                stringResource(
                    if (stats) Res.string.player_stats_on else Res.string.player_stats_off,
                ),
                false,
            ) {
                actions.switchStats()
            },
        )
    val line =
        when (menuBefore) {
            PlayerMenu.Speed -> 0
            PlayerMenu.Quality -> 1
            PlayerMenu.Audio,
            PlayerMenu.Subtitles,
            PlayerMenu.Options,
            PlayerMenu.SubtitleDelay,
            null -> null
        }
    TrackMenu(
        stringResource(Res.string.player_options),
        rows,
        MenuWidth.Normal,
        Modifier.padding(end = ScreenMargin),
        modifier,
        focusLine = line,
    )
}

/** Board PlSpeed. */
@Composable
private fun BoxScope.SpeedMenu(speed: Float, actions: PlayerActions, modifier: Modifier) {
    val normal = stringResource(Res.string.player_speed_normal)
    val units = units()
    val rows = SPEEDS.map { option ->
        MenuLine(units.speed(option), normal.takeIf { option == 1f }, option == speed) {
            actions.chooseSpeed(option)
        }
    }
    TrackMenu(
        stringResource(Res.string.player_speed),
        rows,
        MenuWidth.Normal,
        Modifier.padding(end = ScreenMargin),
        modifier,
    )
}

/** Board PlQuality: Auto, then the bitrates below the source's. */
@Composable
private fun BoxScope.QualityMenu(
    quality: Int?,
    source: Int?,
    directPlay: Boolean,
    actions: PlayerActions,
    modifier: Modifier,
) {
    // The board draws Auto on direct play only: no line under it for a transcode.
    val units = units()
    val auto =
        if (directPlay && source != null)
            stringResource(Res.string.player_direct_play, units.bitrate(source))
        else null
    val rows =
        listOf(
            MenuLine(stringResource(Res.string.player_quality_auto), auto, quality == null) {
                actions.chooseQuality(null)
            },
        ) +
            QUALITIES.filter { source == null || it < source }
                .map { bitrate ->
                    MenuLine(units.bitrate(bitrate), null, bitrate == quality) {
                        actions.chooseQuality(bitrate)
                    }
                }
    TrackMenu(
        stringResource(Res.string.player_quality),
        rows,
        MenuWidth.Normal,
        Modifier.padding(end = ScreenMargin),
        modifier,
    )
}

private fun TrackOption.detail(external: String) =
    listOfNotNull(language, format, external.takeIf { this.external }).joinToString(" · ").ifEmpty {
        null
    }

internal class MenuLine(
    val text: String,
    val detail: String?,
    val selected: Boolean,
    val arrow: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Menu of tracks over the controls, 16 px above them, [layer] on its panel ([MenuHost]). Focus
 * starts on [focusLine], else on the selected line, and stays in the menu. More than
 * [VISIBLE_LINES] lines scroll, with a bar and "18 of 45" after the title.
 */
@Composable
private fun BoxScope.TrackMenu(
    title: String,
    lines: List<MenuLine>,
    width: MenuWidth,
    modifier: Modifier,
    layer: Modifier,
    focusLine: Int? = null,
    footer: @Composable ColumnScope.() -> Unit = {},
) {
    if (LocalTouch.current) return TouchTrackMenu(title, lines, layer, footer)
    val first = remember { FocusRequester() }
    val leaving = LocalLeaving.current
    val screenShown = LocalScreenShown.current
    // Taken when the menu opens: the line Back came from.
    val line = remember { focusLine }
    // Else focus starts on the selected line, else on the first one.
    val start = line ?: lines.indexOfFirst { it.selected }.coerceAtLeast(0)
    var focusedLine by remember { mutableIntStateOf(start) }
    val scrolls = lines.size > VISIBLE_LINES
    MenuPanel(
        title,
        modifier
            .align(Alignment.BottomEnd)
            .padding(bottom = 126.bp)
            .then(layer)
            // Closing, it lets the focus go back to the controls; with the player leaving, to the
            // next screen.
            .focusProperties { onExit = { if (!leaving && screenShown) cancelFocusChange() } }
            .focusGroup(),
        width,
        count =
            if (scrolls) stringResource(Res.string.player_count, focusedLine + 1, lines.size)
            else null,
    ) {
        @Composable
        fun ColumnScope.Lines() = lines.forEachIndexed { i, line ->
            MenuRow(
                line.text,
                line.onClick,
                Modifier.then(if (i == start) Modifier.focusRequester(first) else Modifier)
                    .onFocusChanged { if (it.isFocused) focusedLine = i },
                icon = if (line.selected) Icons.Check else null,
                detail = line.detail,
                arrow = line.arrow,
                selected = line.selected,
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
                    Column(
                        Modifier.fillMaxSize().verticalScroll(scroll).padding(end = 14.bp),
                        verticalArrangement = Arrangement.spacedBy(4.bp),
                    ) {
                        Lines()
                    }
                }
                ScrollBar(scroll, lines.size, Modifier.align(Alignment.TopEnd))
            }
        } else {
            Lines()
        }
        footer()
    }
    LaunchedEffect(Unit) {
        withFrameNanos {}
        first.requestFocus()
    }
}

@Composable
private fun ScrollBar(scroll: ScrollState, lines: Int, modifier: Modifier) {
    Canvas(modifier.width(4.bp).height(LIST_HEIGHT.bp)) {
        val corner = CornerRadius(size.width / 2)
        drawRoundRect(Colors.IconButton, cornerRadius = corner)
        val thumb = size.height * VISIBLE_LINES / lines
        val top =
            if (scroll.maxValue == 0) 0f else (size.height - thumb) * scroll.value / scroll.maxValue
        drawRoundRect(Colors.TextSecondary, Offset(0f, top), Size(size.width, thumb), corner)
    }
}

/**
 * Lines a menu shows before it scrolls: 7 lines of 64 px with 4 px between them (board PlSubsLong).
 */
private const val VISIBLE_LINES = 7
private const val LIST_HEIGHT = 7 * 64 + 6 * 4
