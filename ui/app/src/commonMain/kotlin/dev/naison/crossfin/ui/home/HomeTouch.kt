package dev.naison.crossfin.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import dev.naison.crossfin.core.HomeRow
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.ui.design.AnHero
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.CardProgress
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.Island
import dev.naison.crossfin.ui.design.IslandTab
import dev.naison.crossfin.ui.design.ItemImage
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.PROGRESS_SHADE
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.PosterCard
import dev.naison.crossfin.ui.design.Ripple
import dev.naison.crossfin.ui.design.TitledRow
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.TouchCorners
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.ease
import dev.naison.crossfin.ui.design.islandRoom
import dev.naison.crossfin.ui.design.placeholderFill
import dev.naison.crossfin.ui.design.sized
import dev.naison.crossfin.ui.design.spec
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.touchMargin
import dev.naison.crossfin.ui.design.touchTop
import dev.naison.crossfin.ui.detail.PORTRAIT_SHADE
import dev.naison.crossfin.ui.detail.PhoneImageShades
import dev.naison.crossfin.ui.homeRowName
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.home_continue_watching
import dev.naison.crossfin.ui.resources.home_more
import dev.naison.crossfin.ui.resources.play
import kotlin.math.abs
import kotlin.math.sign
import kotlin.time.Duration
import org.jetbrains.compose.resources.stringResource

/**
 * Home on a phone or a tablet (boards TbLHome, TbPHome): the page scrolls, the rows scroll
 * sideways, the carousel slides under the finger. The carousel picture spans the width. On
 * "Continue watching" a tap on the picture plays, a tap on the title opens the show or the film,
 * touch and hold opens the action window. A part that still loads is not drawn. On a phone (PhNavA)
 * the [Island] takes the place of the tabs and of Search, Settings is alone at the top, and the
 * user is switched from Settings › Account.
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
        val phone = LocalPhone.current
        val portrait = phone || maxHeight > maxWidth
        val width = maxWidth
        val slide = content.slides?.getOrNull(slideIndex)
        val scroll = rememberScrollState()
        // The carousel moves on by itself only while the page is at its top.
        LaunchedEffect(scroll) {
            snapshotFlow { scroll.value == 0 }.collect { actions.onCarouselOnScreen(it) }
        }
        PreloadSlides(content.slides.orEmpty())
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scroll)
                .padding(bottom = if (phone) islandRoom() else 24.tdp),
        ) {
            if (slide != null)
                TouchCarousel(
                    content.slides,
                    slideIndex,
                    moving,
                    shown,
                    actions,
                    portrait,
                    width,
                )
            else Box(Modifier.height(touchTop(portrait) + if (phone) 64.tdp else 72.tdp))
            Column(verticalArrangement = Arrangement.spacedBy(if (phone) 20.tdp else 22.tdp)) {
                content.order.forEach { id -> key(id) { TouchHomeRow(id, content, actions) } }
            }
        }
        if (phone) {
            TopBar(onSettings = actions::openSettings)
            HomeIsland(content.libraries, actions)
            return@BoxWithConstraints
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

@Composable
private fun BoxScope.HomeIsland(libraries: List<Library>, actions: HomeActions) =
    Island(
        IslandTab.Home,
        libraries,
        onHome = {},
        onLibrary = actions::openLibrary,
        onSearch = actions::openSearch,
    )

/**
 * Home of a phone while it loads: grey blocks at the places of PhNavA, as board HoLoad on the TV.
 * Settings and Search work.
 */
@Composable
internal fun PhoneHomeLoading(carousel: Boolean, actions: HomeActions) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().clipToBounds()) {
            if (carousel) {
                Box(Modifier.fillMaxWidth().height(PHONE_IMAGE + PHONE_DOTS)) {
                    Box(
                        Modifier.fillMaxWidth()
                            .height(PHONE_IMAGE)
                            .background(Colors.Backdrop)
                            .background(PORTRAIT_SHADE),
                    )
                    Column(
                        Modifier.fillMaxWidth()
                            .height(PHONE_IMAGE)
                            .padding(horizontal = touchMargin(portrait = true)),
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Placeholder(200.tdp, 32.tdp)
                        Placeholder(180.tdp, 12.tdp, Modifier.padding(top = 12.tdp))
                        Placeholder(310.tdp, 12.tdp, Modifier.padding(top = 14.tdp))
                        Placeholder(240.tdp, 12.tdp, Modifier.padding(top = 8.tdp))
                        Row(
                            Modifier.padding(top = 18.tdp),
                            horizontalArrangement = Arrangement.spacedBy(10.tdp),
                        ) {
                            repeat(2) {
                                Box(
                                    Modifier.weight(1f)
                                        .height(48.tdp)
                                        .placeholderFill(Corners.Full),
                                )
                            }
                        }
                    }
                }
            } else Box(Modifier.height(touchTop() + 64.tdp))
            Placeholder(
                180.tdp,
                16.tdp,
                Modifier.padding(
                    start = touchMargin(portrait = true),
                    top = 5.tdp,
                    bottom = 15.tdp,
                ),
            )
            Row(
                Modifier.wrapContentWidth(Alignment.Start, unbounded = true)
                    .padding(start = touchMargin(portrait = true)),
                horizontalArrangement = Arrangement.spacedBy(12.tdp),
            ) {
                repeat(3) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.tdp)) {
                        Box(Modifier.size(240.tdp, 135.tdp).placeholderFill(TouchCorners.Image))
                        Placeholder(150.tdp, 10.tdp)
                    }
                }
            }
        }
        TopBar(onSettings = actions::openSettings)
        HomeIsland(emptyList(), actions)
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
    val row = content.rows.firstOrNull { it.id == id } ?: return
    val items = row.items?.takeIf { it.isNotEmpty() } ?: return
    TitledRow(homeRowName(id), items, { it.id }) { entry ->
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
 * title and its line. A tap on the picture plays, on the title opens the detail screen. On a phone
 * the picture is 240 × 135 dp (PhNavA).
 */
@Composable
private fun TouchContinueCard(entry: ContinueEntry, actions: HomeActions) {
    val phone = LocalPhone.current
    val width = if (phone) 240.tdp else 300.tdp
    Column(Modifier.width(width), verticalArrangement = Arrangement.spacedBy(6.tdp)) {
        Box(
            Modifier.tap(Ripple(TouchCorners.Image), onLongClick = { actions.hold(entry) }) {
                    actions.play(entry)
                }
                .semantics { role = Role.Button }
                .size(width, if (phone) 135.tdp else 169.tdp)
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
                style = if (phone) Type.CardTitleLarge.sized(15, 20) else Type.CardTitleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                continueSubtitle(entry),
                style =
                    (if (phone) Type.CardLine.sized(13, 18) else Type.CardLine).copy(
                        color = Colors.TextSecondary,
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The carousel of the tablet: the picture over the whole [width] (440 dp high in landscape, 16:9 in
 * [portrait]), the texts of the TV carousel on it, Play and More, and the dots in the centre under
 * them. Picture and texts follow a finger that drags them sideways, with those of the next or the
 * previous slide beside them ([CarouselDrag]); the shades, the buttons and the dots stay in place.
 * Its height is where the first row starts. On a phone (PhNavA) the picture is 420 dp high, the
 * texts end at its bottom and the two buttons share the width.
 */
@Composable
private fun TouchCarousel(
    slides: List<Slide>,
    index: Int,
    moving: Boolean,
    shown: Duration,
    actions: HomeActions,
    portrait: Boolean,
    width: Dp,
) {
    val slide = slides[index]
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()
    val carousel = remember(scope) { CarouselMotion(slide, scope) }
    val changes = carousel.show(slide, motion)
    LaunchedEffect(changes) { carousel.play() }
    LaunchedEffect(changes, motion, moving, shown) { carousel.zoom(motion, moving, shown) }
    val layered = motion != Motion.None
    val phone = LocalPhone.current
    val imageHeight =
        when {
            phone -> PHONE_IMAGE
            portrait -> width * 9 / 16
            else -> 440.tdp
        }
    val textTop = if (portrait) imageHeight - 160.tdp else 130.tdp
    val dotsTop =
        when {
            phone -> imageHeight + 12.tdp
            portrait -> imageHeight + 150.tdp
            else -> 412.tdp
        }
    val currentSlides by rememberUpdatedState(slides)
    val currentActions by rememberUpdatedState(actions)
    // The slide [step] places from the one on screen; it wraps.
    fun slideAt(step: Int): Slide {
        val shownId = carousel.texts.last().slide.id
        val at = currentSlides.indexOfFirst { it.id == shownId }
        return currentSlides[(at + step).mod(currentSlides.size)]
    }
    val drag =
        remember(carousel) {
            CarouselDrag(
                scope,
                onHold = { held ->
                    if (!held) carousel.settled()
                    currentActions.onCarouselFocus(held)
                },
            ) { step ->
                carousel.land(slideAt(step))
                if (step > 0) currentActions.nextSlide() else currentActions.previousSlide()
            }
        }
    DisposableEffect(drag) { onDispose { currentActions.onCarouselFocus(false) } }
    val side by remember(drag) { derivedStateOf { -sign(drag.offset).toInt() } }
    val neighbour = if (side == 0) null else carousel.neighbour(slideAt(side))
    val widthPx = with(LocalDensity.current) { width.toPx() }
    val flingSpeed = with(LocalDensity.current) { FLING.toPx() }
    // A layer of the slide [place] widths from the one shown, where the finger puts it.
    fun Modifier.at(place: Int) = graphicsLayer { translationX = (place + drag.offset) * widthPx }
    Box(
        Modifier.fillMaxWidth()
            .height(if (phone) imageHeight + PHONE_DOTS else dotsTop + 40.tdp)
            .draggable(
                rememberDraggableState { drag.move(it / widthPx) },
                Orientation.Horizontal,
                enabled = slides.size > 1,
                onDragStarted = { drag.start() },
                onDragStopped = { speed ->
                    drag.release(
                        if (abs(speed) >= flingSpeed) sign(speed) else 0f,
                        motion.spec(ease(AnHero.SETTLE), ease(AnHero.SETTLE)),
                    )
                },
            ),
    ) {
        Box(
            Modifier.fillMaxWidth().height(imageHeight).background(Colors.Backdrop).clipToBounds(),
        ) {
            // One list: the picture of a slide that lands is not composed again.
            (carousel.images + listOfNotNull(neighbour?.image)).forEach { layer ->
                key(layer) {
                    val place = if (layer === neighbour?.image) side else 0
                    Box(Modifier.fillMaxSize().at(place).clipToBounds()) {
                        CarouselImage(layer, layered)
                    }
                }
            }
            if (phone) PhoneImageShades(top = 110, topShade = Colors.PhoneTopShade, bottom = 300)
            else
                Box(Modifier.fillMaxSize().background(if (portrait) SHADE_PORTRAIT else SHADE_SIDE))
            if (!portrait)
                Box(
                    Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(160.tdp)
                        .background(SHADE_BOTTOM),
                )
        }
        val margin = touchMargin(portrait)
        Column(
            if (phone)
                Modifier.fillMaxWidth()
                    .height(imageHeight)
                    .padding(horizontal = margin)
                    .wrapContentHeight(Alignment.Bottom)
            else Modifier.padding(start = margin, top = textTop),
        ) {
            Box(if (phone) Modifier.fillMaxWidth() else Modifier.width(CAROUSEL_TEXT_WIDTH)) {
                (carousel.texts + listOfNotNull(neighbour?.texts)).forEach { layer ->
                    key(layer) {
                        val place = if (layer === neighbour?.texts) side else 0
                        Box(Modifier.at(place)) { CarouselTexts(layer, layered) }
                    }
                }
            }
            Row(
                Modifier.padding(top = if (phone) 14.tdp else 16.bp),
                horizontalArrangement = Arrangement.spacedBy(if (phone) 10.tdp else 12.tdp),
            ) {
                val half = if (phone) Modifier.weight(1f) else Modifier
                Button(
                    stringResource(Res.string.play),
                    { actions.play(slide) },
                    half,
                    icon = Icons.Play,
                    size = ButtonSize.Carousel,
                    primary = true,
                )
                Button(
                    stringResource(Res.string.home_more),
                    { actions.more(slide) },
                    half,
                    size = ButtonSize.Carousel,
                )
            }
        }
        Row(
            Modifier.align(Alignment.TopCenter).padding(top = dotsTop + 4.tdp),
            horizontalArrangement = Arrangement.spacedBy(6.tdp),
        ) {
            repeat(slides.size) { i ->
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

/** Height of the carousel picture of a phone, and of the dots down to the first row (PhNavA). */
private val PHONE_IMAGE = 420.tdp
private val PHONE_DOTS = 36.tdp

/** Speed of a finger, per second, from which it flings the carousel to the next slide. */
private val FLING = 400.tdp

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
