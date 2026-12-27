package dev.naison.crossfin.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import dev.naison.crossfin.core.HomeRow
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.CardProgress
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.ItemImage
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.PROGRESS_SHADE
import dev.naison.crossfin.ui.design.PosterCard
import dev.naison.crossfin.ui.design.Ripple
import dev.naison.crossfin.ui.design.TitledRow
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.TouchCorners
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.touchMargin
import dev.naison.crossfin.ui.design.touchTop
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.home_continue_watching
import dev.naison.crossfin.ui.resources.home_more
import dev.naison.crossfin.ui.resources.home_recently_added
import dev.naison.crossfin.ui.resources.play
import kotlin.time.Duration
import org.jetbrains.compose.resources.stringResource

/**
 * Home on a phone or a tablet (boards TbLHome, TbPHome): the page scrolls, the rows scroll
 * sideways, a swipe on the carousel changes the slide. The carousel picture spans the width. On
 * "Continue watching" a tap on the picture plays, a tap on the title opens the show or the film,
 * touch and hold opens the action window; the title of a "Recently added" row opens its library. A
 * part that still loads is not drawn.
 */
@Composable
internal fun TouchHome(
    content: HomeContent,
    slideIndex: Int,
    moving: Boolean,
    shown: Duration,
    userName: String?,
    actions: HomeActions,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val portrait = maxHeight > maxWidth
        val width = maxWidth
        val slide = content.slides?.getOrNull(slideIndex)
        val scroll = rememberScrollState()
        // The carousel moves on by itself only while the page is at its top.
        LaunchedEffect(scroll) {
            snapshotFlow { scroll.value == 0 }.collect { actions.onCarouselOnScreen(it) }
        }
        PreloadSlides(content.slides.orEmpty())
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 24.tdp)) {
            if (slide != null)
                TouchCarousel(
                    slide,
                    content.slides.size,
                    slideIndex,
                    moving,
                    shown,
                    actions,
                    portrait,
                    width,
                )
            else Box(Modifier.height(touchTop(portrait) + 72.tdp))
            Column(verticalArrangement = Arrangement.spacedBy(22.tdp)) {
                content.order.forEach { id -> key(id) { TouchHomeRow(id, content, actions) } }
            }
        }
        TopBar(
            tabs = content.libraries.map { it.name },
            onTab = { actions.openLibrary(content.libraries[it]) },
            onSearch = actions::openSearch,
            onSettings = actions::openSettings,
            userName = userName,
            onUser = actions::switchUser,
        )
    }
}

/** The row [id] of Settings › Home screen; nothing when it is empty or still loads. */
@Composable
private fun TouchHomeRow(id: String, content: HomeContent, actions: HomeActions) {
    if (id == HomeRow.CONTINUE_WATCHING) {
        val entries = content.continueWatching?.takeIf { it.isNotEmpty() } ?: return
        TitledRow(stringResource(Res.string.home_continue_watching), entries, { it.id }) { entry ->
            TouchContinueCard(entry, actions)
        }
        return
    }
    val row = content.rows.firstOrNull { HomeRow.recentlyAdded(it.library.id) == id } ?: return
    val items = row.items?.takeIf { it.isNotEmpty() } ?: return
    TitledRow(
        stringResource(Res.string.home_recently_added, row.library.name),
        items,
        { it.id },
        onTitle = { actions.openLibrary(row.library) },
    ) { entry ->
        PosterCard(
            entry.title,
            entry.image,
            entry.kind,
            { actions.open(entry) },
            watched = entry.watched,
            remaining = entry.remaining,
        )
    }
}

/**
 * "Continue watching" card of the tablet: 300 × 169 dp picture with the progress bar, then the
 * title and its line. A tap on the picture plays, on the title opens the detail screen.
 */
@Composable
private fun TouchContinueCard(entry: ContinueEntry, actions: HomeActions) {
    Column(Modifier.width(300.tdp), verticalArrangement = Arrangement.spacedBy(6.tdp)) {
        Box(
            Modifier.tap(Ripple(TouchCorners.Image), onLongClick = { actions.hold(entry) }) {
                    actions.play(entry)
                }
                .semantics { role = Role.Button }
                .size(300.tdp, 169.tdp)
                .clip(TouchCorners.Image)
                .background(Colors.ImageBox),
        ) {
            ItemImage(entry.image, entry.kind, Modifier.fillMaxSize(), shape = TouchCorners.Image)
            if (entry.progress != null) {
                Box(
                    Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(40.tdp)
                        .background(PROGRESS_SHADE),
                )
                CardProgress(
                    entry.progress,
                    Modifier.align(Alignment.BottomCenter)
                        .padding(start = 10.tdp, end = 10.tdp, bottom = 9.tdp),
                    track = Colors.ContinueTrack,
                    roundFill = true,
                )
            }
        }
        Column(Modifier.fillMaxWidth().tap { actions.openTitle(entry) }) {
            BasicText(
                entry.title,
                style = Type.CardTitleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                continueSubtitle(entry),
                style = Type.CardLine.copy(color = Colors.TextSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The carousel of the tablet: the picture over the whole [width] (440 dp high in landscape, 16:9 in
 * [portrait]), the texts of the TV carousel on it, Play and More, and the dots in the centre under
 * them. A swipe to the left or the right shows the next or the previous slide. Its height is where
 * the first row starts.
 */
@Composable
private fun TouchCarousel(
    slide: Slide,
    count: Int,
    index: Int,
    moving: Boolean,
    shown: Duration,
    actions: HomeActions,
    portrait: Boolean,
    width: Dp,
) {
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()
    val carousel = remember(scope) { CarouselMotion(slide, scope) }
    val changes = carousel.show(slide, motion)
    LaunchedEffect(changes) { carousel.play() }
    LaunchedEffect(changes, motion, moving, shown) { carousel.zoom(motion, moving, shown) }
    val layered = motion != Motion.None
    val imageHeight = if (portrait) width * 9 / 16 else 440.tdp
    val textTop = if (portrait) imageHeight - 160.tdp else 130.tdp
    val dotsTop = if (portrait) imageHeight + 150.tdp else 412.tdp
    val swipe = rememberUpdatedState(actions)
    Box(
        Modifier.fillMaxWidth().height(dotsTop + 40.tdp).pointerInput(Unit) {
            var moved = 0f
            detectHorizontalDragGestures(
                onDragStart = { moved = 0f },
                onDragEnd = {
                    if (moved <= -SWIPE.toPx()) swipe.value.nextSlide()
                    else if (moved >= SWIPE.toPx()) swipe.value.previousSlide()
                },
            ) { _, amount ->
                moved += amount
            }
        },
    ) {
        Box(
            Modifier.fillMaxWidth().height(imageHeight).background(Colors.Backdrop).clipToBounds(),
        ) {
            carousel.images.forEach { layer -> key(layer) { CarouselImage(layer, layered) } }
            Box(Modifier.fillMaxSize().background(if (portrait) SHADE_PORTRAIT else SHADE_SIDE))
            if (!portrait)
                Box(
                    Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(160.tdp)
                        .background(SHADE_BOTTOM),
                )
        }
        Column(Modifier.padding(start = touchMargin(portrait), top = textTop)) {
            Box(Modifier.width(CAROUSEL_TEXT_WIDTH)) {
                carousel.texts.forEach { layer -> key(layer) { CarouselTexts(layer, layered) } }
            }
            Row(
                Modifier.padding(top = 16.bp),
                horizontalArrangement = Arrangement.spacedBy(12.tdp),
            ) {
                Button(
                    stringResource(Res.string.play),
                    { actions.play(slide) },
                    icon = Icons.Play,
                    size = ButtonSize.Carousel,
                    primary = true,
                )
                Button(
                    stringResource(Res.string.home_more),
                    { actions.more(slide) },
                    size = ButtonSize.Carousel,
                )
            }
        }
        Row(
            Modifier.align(Alignment.TopCenter).padding(top = dotsTop + 4.tdp),
            horizontalArrangement = Arrangement.spacedBy(6.tdp),
        ) {
            repeat(count) { i ->
                Box(
                    Modifier.size(if (i == index) 28.tdp else 10.tdp, 4.tdp)
                        .background(
                            if (i == index) Colors.Text else Colors.CarouselDot,
                            Corners.Full,
                        ),
                )
            }
        }
    }
}

/** How far a finger moves sideways on the carousel to change the slide. */
private val SWIPE = 48.tdp

/** Landscape: dark at the left, behind the texts, and a fade to black at the bottom. */
private val SHADE_SIDE =
    Brush.horizontalGradient(
        0f to Colors.BackdropShade,
        0.35f to Colors.CarouselShadeMiddle,
        0.65f to Color.Transparent,
    )
private val SHADE_BOTTOM = Brush.verticalGradient(listOf(Color.Transparent, Color.Black))

/** Portrait: black over the lower two thirds of the picture, behind the texts. */
private val SHADE_PORTRAIT =
    Brush.verticalGradient(
        0f to Color.Transparent,
        1f / 3 to Color.Transparent,
        0.6f to Colors.TouchShade,
        1f to Color.Black,
    )
