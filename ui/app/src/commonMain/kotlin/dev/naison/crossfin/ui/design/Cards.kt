package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.badge_episodes_left
import dev.naison.crossfin.ui.resources.badge_watched
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Poster widths, as drawn: rows on Home; rows of Search and Cast detail; the library grid. Height
 * is 1.5 × width. [touchWidth]: on a tablet, 150 dp and 126 dp; [phoneWidth]: on a phone, 112 dp
 * (PhNavA, PhSearch2); null: the width its place gives (a column of the grid).
 */
enum class PosterSize(
    internal val width: Int,
    internal val touchWidth: Int?,
    internal val phoneWidth: Int?,
) {
    Row(208, 225, 168),
    Result(208, 189, 168),
    Grid(188, null, null),
}

/**
 * Film or show poster. [remaining]: episodes left to watch (shows); [watched]: check mark. Each
 * badge shows only when its setting is on ("Watched badges", "Episode count badge"). Focused: ring
 * and 1.06 enlargement. [padded]: 4 px on each side of the texts; Home and the library draw a title
 * alone without, Search with (boards HomeRows, Library, SeResult).
 */
@Composable
fun PosterCard(
    title: String,
    image: String?,
    kind: ImageKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: PosterSize = PosterSize.Row,
    subtitle: String? = null,
    watched: Boolean = false,
    remaining: Int? = null,
    padded: Boolean = subtitle != null,
) {
    var focused by remember { mutableStateOf(false) }
    val presses = rememberPresses()
    Column(
        modifier
            .focusClick(onClick, { focused = it }, enlarge = 1.06f, presses = presses)
            .semantics(mergeDescendants = true) { role = Role.Button }
            .cardWidth(size.here()),
        verticalArrangement = Arrangement.spacedBy(textGap()),
    ) {
        CardFrame(size.here(), 2f / 3, focused, presses = presses) {
            CardImage(image, kind)
            val display = LocalDisplay.current
            when {
                remaining != null ->
                    if (display.episodeCountBadge)
                        CountBadge(remaining, Modifier.align(Alignment.TopEnd))
                watched && display.watchedBadges -> WatchedBadge(Modifier.align(Alignment.TopEnd))
            }
        }
        // On the boards a poster title alone has no side padding; with a sub-line both have 4 px.
        CardTexts(title, subtitle, Type.CardTitle, padded)
    }
}

/**
 * "Continue watching" card of Home: 408 px wide, progress bar on the picture. Focused: ring and
 * 1.08 enlargement from its left edge, which pushes the next cards. [pushed]: a card before it in
 * its row has the focus; at Normal it slides to its new place (AnFocusNorm). [selected] and
 * [onLongClick]: as on [EpisodeCard].
 */
@Composable
fun ContinueCard(
    title: String,
    subtitle: String,
    image: String?,
    kind: ImageKind,
    progress: Float?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pushed: Boolean = false,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    // The push moves the card at once; a translation from its old place to the new one draws the
    // slide.
    val push = if (pushed) 1f else 0f
    val keys = LocalKeys.current
    val slide by
        animateFloatAsState(
            push,
            LocalMotion.current.spec(if (keys.arrowMove()) ease(keys.glideMillis()) else null),
        )
    val density = LocalDensity.current
    val shift =
        with(density) {
            (widened(CONTINUE_WIDTH.roundToPx(), CONTINUE_ENLARGE) - CONTINUE_WIDTH.roundToPx())
                .toFloat()
        }
    Column(
        modifier
            .offset(x = CONTINUE_SHIFT)
            .graphicsLayer { translationX = (slide - push) * shift }
            .widenWhenFocused(focused, CONTINUE_ENLARGE)
            .focusClick(
                onClick,
                { focused = it },
                onLongClick = onLongClick,
                enlarge = CONTINUE_ENLARGE,
                enlargeFrom = TransformOrigin(0f, 0.5f),
            )
            .semantics(mergeDescendants = true) { role = Role.Button }
            .width(CONTINUE_WIDTH),
        verticalArrangement = Arrangement.spacedBy(CONTINUE_TEXT_GAP),
    ) {
        CardFrame(
            CONTINUE_IMAGE_WIDTH,
            CONTINUE_IMAGE_WIDTH.toFloat() / CONTINUE_IMAGE_HEIGHT,
            focused,
            modifier = Modifier.padding(CONTINUE_RING_ROOM),
            selected = selected,
        ) {
            CardImage(image, kind)
            if (progress != null) {
                Box(
                    Modifier.align(Alignment.BottomCenter)
                        .padding(3.bp)
                        .fillMaxWidth()
                        .height(72.bp)
                        .background(PROGRESS_SHADE),
                )
                CardProgress(
                    progress,
                    Modifier.align(Alignment.BottomCenter)
                        .padding(start = 19.bp, end = 19.bp, bottom = 17.bp),
                    track = Colors.ContinueTrack,
                    roundFill = true,
                )
            }
        }
        CardTexts(title, subtitle, Type.CardTitleLarge)
    }
}

/**
 * Episode card: 320×180 px. [watched]: dimmed picture, grey title, check mark ("Watched badges").
 * [progress]: bar for an episode in progress. [selected]: white outline while its action window is
 * open. [onLongClick]: "hold OK". Marked as watched at Normal, the check grows in and the rest
 * crossfades ([Mark]).
 */
@Composable
fun EpisodeCard(
    title: String,
    subtitle: String?,
    image: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    watched: Boolean = false,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val presses = rememberPresses()
    val mark = remember { Mark() }
    mark.update(watched, progress, LocalMotion.current)
    LaunchedEffect(mark.marks) { mark.play() }
    // Read while the mark plays only: 150 ms of one card.
    val rest = if (mark.playing) mark.rest else 1f
    Column(
        modifier
            .focusClick(
                onClick,
                { focused = it },
                onLongClick = onLongClick,
                enlarge = 1.06f,
                presses = presses,
            )
            .semantics(mergeDescendants = true) { role = Role.Button }
            .cardWidth(episodeWidth()),
        verticalArrangement = Arrangement.spacedBy(textGap()),
    ) {
        CardFrame(episodeWidth(), 16f / 9, focused, selected = selected, presses = presses) {
            CardImage(
                image,
                ImageKind.Episode,
                alpha =
                    when {
                        !watched -> 1f
                        mark.playing -> 1f - (1f - WATCHED_ALPHA) * rest
                        else -> WATCHED_ALPHA
                    },
            )
            val bar = progress ?: mark.lastProgress.takeIf { mark.playing }
            if (bar != null) {
                CardProgress(
                    bar,
                    Modifier.align(Alignment.BottomCenter)
                        .padding(start = 17.bp, end = 17.bp, bottom = 15.bp)
                        .then(
                            if (progress == null) Modifier.graphicsLayer { alpha = 1f - mark.rest }
                            else Modifier,
                        ),
                    track = Colors.EpisodeTrack,
                    roundFill = false,
                )
            }
            if (watched && LocalDisplay.current.watchedBadges) {
                WatchedBadge(
                    Modifier.align(Alignment.TopEnd)
                        .then(
                            if (mark.playing)
                                Modifier.graphicsLayer {
                                    alpha = mark.check
                                    val scale =
                                        AnMark.NORMAL_CHECK_SCALE +
                                            (1f - AnMark.NORMAL_CHECK_SCALE) * mark.check
                                    scaleX = scale
                                    scaleY = scale
                                }
                            else Modifier,
                        ),
                )
            }
        }
        CardTexts(
            title,
            subtitle,
            Type.CardTitle.copy(
                color =
                    when {
                        !watched -> Colors.Text
                        mark.playing -> lerp(Colors.Text, Colors.TextSecondary, rest)
                        else -> Colors.TextSecondary
                    },
            ),
        )
    }
}

/**
 * Marked as watched (AnMarkNorm): when [update] sees the card become watched at Normal, [check]
 * goes from 0 to 1 in [AnMark.NORMAL_CHECK] (the check grows from half size and fades in) and
 * [rest] in [AnMark.NORMAL_REST] (the picture dims, the title turns grey, the progress bar fades
 * out), played by [play]. At Minimal, and for the other changes, at once.
 */
private class Mark {
    var check by mutableFloatStateOf(1f)
        private set

    var rest by mutableFloatStateOf(1f)
        private set

    var playing by mutableStateOf(false)
        private set

    /** The progress bar shown before the mark, which fades out. */
    var lastProgress: Float? = null
        private set

    private var watched: Boolean? = null

    /** Changes of the mark so far: each restarts [play]. */
    var marks = 0
        private set

    /**
     * Written in composition, as rememberUpdatedState does: the card is composed with the check
     * hidden in the frame it becomes watched; [play] then shows it.
     */
    fun update(watched: Boolean, progress: Float?, motion: Motion) {
        val before = this.watched
        this.watched = watched
        if (progress != null) lastProgress = progress
        if (before == null || before == watched) return
        marks++
        if (!watched || motion != Motion.Normal) {
            playing = false
            return
        }
        check = 0f
        rest = 0f
        playing = true
    }

    suspend fun play() {
        if (!playing) return
        coroutineScope {
            launch {
                animate(0f, 1f, animationSpec = ease(AnMark.NORMAL_REST)) { value, _ ->
                    rest = value
                }
            }
            animate(0f, 1f, animationSpec = ease(AnMark.NORMAL_CHECK)) { value, _ -> check = value }
        }
        playing = false
        lastProgress = null
    }
}

/**
 * Cast or guest card: photo 168×252 px, name, role. [onClick] null: it opens nothing; it still
 * takes the focus on the TV, and answers no touch (the player's rows).
 */
@Composable
fun PersonCard(
    name: String,
    role: String?,
    image: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val presses = rememberPresses()
    Column(
        modifier
            .then(
                // Takes the tap, which else reaches what is under the cards.
                if (onClick == null && presses != null)
                    Modifier.pointerInput(Unit) { detectTapGestures {} }
                else
                    Modifier.focusClick(
                        onClick ?: {},
                        { focused = it },
                        enlarge = 1.06f,
                        presses = presses,
                    ),
            )
            .semantics(mergeDescendants = true) { if (onClick != null) this.role = Role.Button }
            .width(personWidth().bp),
        verticalArrangement = Arrangement.spacedBy(textGap()),
    ) {
        CardFrame(personWidth(), 2f / 3, focused, presses = presses) {
            CardImage(image, ImageKind.Person)
        }
        CardTexts(name, role, Type.CardTitle)
    }
}

/**
 * Loading placeholder of a poster: no ring, no focus. [lines]: 1 (title) or 2 (title and sub-line).
 * [padded]: as on [PosterCard].
 */
@Composable
fun PosterCardPlaceholder(
    modifier: Modifier = Modifier,
    size: PosterSize = PosterSize.Row,
    lines: Int = 1,
    padded: Boolean = lines > 1,
) {
    val w = size.width
    val texts = listOf(w * 7 / 10, w * 42 / 100).take(lines)
    CardPlaceholder(size.here(), 2f / 3, texts, modifier, padded)
}

/** Loading placeholder of an episode card. */
@Composable
fun EpisodeCardPlaceholder(modifier: Modifier = Modifier) =
    CardPlaceholder(episodeWidth(), 16f / 9, listOf(224, 134), modifier)

/** Loading placeholder of a person card. */
@Composable
fun PersonCardPlaceholder(modifier: Modifier = Modifier) =
    CardPlaceholder(personWidth(), 2f / 3, listOf(117, 70), modifier)

/** Loading placeholder of a "Continue watching" card. */
@Composable
fun ContinueCardPlaceholder(modifier: Modifier = Modifier) {
    Column(
        modifier.offset(x = CONTINUE_SHIFT).width(CONTINUE_WIDTH),
        verticalArrangement = Arrangement.spacedBy(CONTINUE_TEXT_GAP),
    ) {
        Box(
            Modifier.padding(CONTINUE_RING_ROOM)
                .size(CONTINUE_IMAGE_WIDTH.bp, CONTINUE_IMAGE_HEIGHT.bp)
                .placeholderFill(Corners.Card),
        )
        Column(Modifier.padding(horizontal = 4.bp)) {
            PlaceholderLine(250, 33)
            PlaceholderLine(120, 27)
        }
    }
}

/** Film detail: technical label in a white outline ("4K", "HDR10", "DTS-HD MA 5.1"). */
@Composable
fun QualityBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(if (LocalPhone.current) 22.tdp else 30.bp)
            .border(2.bp, Colors.QualityBadge, BADGE)
            .padding(horizontal = 9.bp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(text, style = Type.BadgeLabel, maxLines = 1)
    }
}

/** Film detail: age rating in a grey outline, inside the grey info line ("12"). */
@Composable
fun RatingBadge(text: String, modifier: Modifier = Modifier) {
    val style = if (LocalPhone.current) Type.Rating.sized(12, 16) else Type.Rating
    Box(
        modifier.border(2.bp, Colors.TextSecondary, BADGE).padding(horizontal = 7.bp),
    ) {
        BasicText(text, style = style.copy(color = Colors.TextSecondary), maxLines = 1)
    }
}

/** White progress bar on a picture: 8 px high, [progress] from 0 to 1. */
@Composable
internal fun CardProgress(progress: Float, modifier: Modifier, track: Color, roundFill: Boolean) {
    Box(modifier.fillMaxWidth().height(8.bp).clip(Corners.Full).background(track)) {
        Box(
            Modifier.fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .background(Colors.Text, if (roundFill) Corners.Full else RectangleShape),
        )
    }
}

/** The width of a card in board px; null: the width its place gives. */
private fun Modifier.cardWidth(width: Int?) = if (width != null) width(width.bp) else fillMaxWidth()

/**
 * The box of a card's picture, [ratio] wide for 1 high. With a [width] its height is fixed: a card
 * cut by the edge of the screen keeps it.
 */
private fun Modifier.cardImage(width: Int?, ratio: Float) =
    if (width != null) size(width.bp, (width / ratio).roundToInt().bp)
    else fillMaxWidth().aspectRatio(ratio)

@Composable
private fun PosterSize.here(): Int? =
    when {
        LocalPhone.current -> phoneWidth
        LocalTouch.current -> touchWidth
        else -> width
    }

/** Width of an episode card: 320 px; on a tablet 240 dp (TbLSearch), on a phone 200 dp. */
@Composable
private fun episodeWidth() =
    when {
        LocalPhone.current -> EPISODE_PHONE_WIDTH
        LocalTouch.current -> EPISODE_TOUCH_WIDTH
        else -> EPISODE_WIDTH
    }

/** Width of a cast or guest card: 168 px; on a phone 96 dp (PhFilm1). */
@Composable private fun personWidth() = if (LocalPhone.current) PERSON_PHONE_WIDTH else PERSON_WIDTH

/** Space between the picture of a card and its texts. */
@Composable private fun textGap() = if (LocalPhone.current) 6.tdp else CARD_TEXT_GAP

/**
 * The picture of a card, 3 px inside its frame; by touch, where the frame draws no ring, over the
 * whole frame.
 */
@Composable
private fun CardImage(image: String?, kind: ImageKind, alpha: Float = 1f) {
    val touch = LocalTouch.current
    ItemImage(
        image,
        kind,
        Modifier.fillMaxSize().then(if (touch) Modifier else Modifier.padding(3.bp)),
        alpha = alpha,
        shape = if (touch) Corners.Card else Corners.Image,
    )
}

/**
 * Picture box of a card, see [cardImage]: ring when focused, white outline when [selected], the
 * ripple of its [presses].
 */
@Composable
private fun CardFrame(
    width: Int?,
    ratio: Float,
    focused: Boolean,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    presses: InteractionSource? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .cardImage(width, ratio)
            .pressedImage(presses, Corners.Card)
            .focusRing(focused, Corners.Card, ring = 6.bp)
            .selectedOutline(selected && !focused, Corners.Card)
            .background(Colors.ImageBox, Corners.Card),
        content = content,
    )
}

@Composable
private fun CardTexts(
    title: String,
    subtitle: String?,
    titleStyle: TextStyle,
    padded: Boolean = true,
) {
    if (LocalPhone.current) {
        Column {
            BasicText(
                title,
                style = titleStyle.sized(13, 18),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null)
                BasicText(
                    subtitle,
                    style = Type.CardLine.sized(12, 17).copy(color = Colors.TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
        }
        return
    }
    Column(
        Modifier.padding(horizontal = if (padded) 4.bp else 0.bp),
        verticalArrangement = Arrangement.spacedBy(2.bp),
    ) {
        BasicText(title, style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) {
            BasicText(
                subtitle,
                style = Type.CardLine.copy(color = Colors.TextSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CardPlaceholder(
    width: Int?,
    ratio: Float,
    lines: List<Int>,
    modifier: Modifier,
    padded: Boolean = lines.size > 1,
) {
    Column(modifier.cardWidth(width), verticalArrangement = Arrangement.spacedBy(textGap())) {
        Box(Modifier.cardImage(width, ratio).placeholderFill(Corners.Card))
        Column(Modifier.padding(horizontal = if (padded) 4.bp else 0.bp)) {
            lines.forEachIndexed { i, w -> PlaceholderLine(w, if (i == 0) 30 else 26) }
        }
    }
}

@Composable
private fun PlaceholderLine(width: Int, lineHeight: Int) {
    Box(Modifier.height(lineHeight.bp), contentAlignment = Alignment.CenterStart) {
        Placeholder(width.bp, 14.bp)
    }
}

/** "Watched" badge: white circle with a check mark, top right of the picture. */
@Composable
internal fun WatchedBadge(modifier: Modifier) {
    val label = stringResource(Res.string.badge_watched)
    val phone = LocalPhone.current
    Box(
        modifier
            .padding(if (phone) 6.tdp else 13.bp)
            .size(if (phone) 22.tdp else 38.bp)
            .badgeShadow()
            .background(Colors.Text, CircleShape)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.CheckBadge, if (phone) 14.tdp else 22.bp, Color.Black)
    }
}

/** Episodes left to watch, top right of a show poster. */
@Composable
private fun CountBadge(count: Int, modifier: Modifier) {
    val label = pluralStringResource(Res.plurals.badge_episodes_left, count, count)
    val phone = LocalPhone.current
    val height = if (phone) 22.tdp else 38.bp
    Box(
        modifier
            .padding(if (phone) 6.tdp else 13.bp)
            .height(height)
            .widthIn(min = height)
            .badgeShadow()
            .background(Colors.Text, Corners.Full)
            .padding(horizontal = if (phone) 6.tdp else 11.bp)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        val style = if (phone) Type.BadgeCount.sized(12) else Type.BadgeCount
        BasicText(count.toString(), style = style.copy(color = Color.Black))
    }
}

internal fun Modifier.badgeShadow() =
    dropShadow(
        Corners.Full,
        Shadow(radius = 8.bp, color = Colors.BadgeShadow, offset = DpOffset(0.bp, 2.bp)),
    )

/** Opacity of a watched episode's picture. */
internal const val WATCHED_ALPHA = 0.55f

/** Sizes that a card and its loading placeholder share, in board px. */
private const val EPISODE_WIDTH = 320
private const val EPISODE_TOUCH_WIDTH = 360
private const val EPISODE_PHONE_WIDTH = 300
private const val PERSON_WIDTH = 168
private const val PERSON_PHONE_WIDTH = 144
private const val CONTINUE_IMAGE_WIDTH = 396
private const val CONTINUE_IMAGE_HEIGHT = 225

/** A "Continue watching" card: its picture with 6 px of room for the ring on each side. */
private val CONTINUE_WIDTH = 408.bp
private val CONTINUE_RING_ROOM = 6.bp
private val CONTINUE_SHIFT = (-4).bp
private val CONTINUE_TEXT_GAP = 10.bp
private const val CONTINUE_ENLARGE = 1.08f

/** 4 px gap, plus the 6 px of the ring's room that the boards keep under the picture. */
private val CARD_TEXT_GAP = 10.bp

internal val PROGRESS_SHADE =
    Brush.verticalGradient(listOf(Color.Transparent, Colors.ProgressShade))

/** Corners of the labels of the film detail. */
private val BADGE = RoundedCornerShape(6.bp)
