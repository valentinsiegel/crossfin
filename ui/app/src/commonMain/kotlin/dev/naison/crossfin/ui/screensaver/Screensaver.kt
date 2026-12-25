package dev.naison.crossfin.ui.screensaver

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.DisplaySettings
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.SaverPicture
import dev.naison.crossfin.core.ScreensaverRepository
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.ui.UiGraph
import dev.naison.crossfin.ui.design.AnSaver
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Crossfade
import dev.naison.crossfin.ui.design.LocalDisplay
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.Logo
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.Picture
import dev.naison.crossfin.ui.design.ProvideMotion
import dev.naison.crossfin.ui.design.ProvideTextStyles
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.ease
import dev.naison.crossfin.ui.design.mainDelay
import dev.naison.crossfin.ui.design.minuteOfDay
import dev.naison.crossfin.ui.design.normalCrossing
import dev.naison.crossfin.ui.design.spec
import dev.naison.crossfin.ui.design.timeText
import dev.naison.crossfin.ui.design.url
import dev.naison.crossfin.ui.start.autoSignInAccount
import dev.zacsweers.metro.Inject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/*
 * The screensaver, in the app and as Android's screensaver (boards Saver1, Saver12, SaverTL, SaverBR,
 * SaverNoLogo, SaverNoTitle, HandBehave). Its settings are in Settings › Screensaver.
 */

/** Corner of the clock, in the order it moves: clockwise from the top right. */
internal enum class ClockCorner {
    TopRight,
    BottomRight,
    BottomLeft,
    TopLeft,
}

/**
 * The corner the clock moves to after this one; bottom left is skipped while the [logo] is shown
 * there.
 */
internal fun ClockCorner.next(logo: Boolean): ClockCorner {
    val next = ClockCorner.entries[(ordinal + 1) % ClockCorner.entries.size]
    return if (logo && next == ClockCorner.BottomLeft) next.next(logo) else next
}

/**
 * A picture to show: the backdrop's URL, the logo's, and the title's name, shown when it has no
 * logo.
 */
internal data class SaverSlide(val picture: String, val logo: String?, val name: String)

/** [logo]: "Show the logo". */
internal data class ScreensaverUiState(
    val slide: SaverSlide? = null,
    val logo: Boolean = false,
    val corner: ClockCorner = ClockCorner.TopRight,
)

/**
 * The pictures to show, one per title in a random order: with [screen], only the pictures at least
 * as large, or every picture when none is ("Only high-resolution pictures"). A picture of unknown
 * size is not large.
 */
internal fun choosePictures(
    pictures: List<SaverPicture>,
    screen: IntSize?,
    random: Random = Random,
): List<SaverPicture> {
    val large =
        if (screen == null) pictures
        else
            pictures.filter { (it.width ?: 0) >= screen.width && (it.height ?: 0) >= screen.height }
    return large
        .ifEmpty { pictures }
        .groupBy { it.itemId }
        .values
        .map { it.random(random) }
        .shuffled(random)
}

/**
 * What the screensaver shows while [run] runs: a new picture every [PICTURE_TIME] ms, from batches
 * of [BATCH] titles of the libraries chosen; the clock changes corner every [CLOCK_TIME] ms when
 * "Move the clock" is on. The settings are read when it starts.
 */
@Inject
internal class ScreensaverModel(
    private val home: HomeRepository,
    private val screensaver: ScreensaverRepository,
    private val settings: SettingsRepository,
    private val images: ImageUrls,
) {
    private val _state = MutableStateFlow(ScreensaverUiState())
    val state: StateFlow<ScreensaverUiState> = _state.asStateFlow()

    /** [screen]: the TV's screen mode in pixels. */
    suspend fun run(screen: IntSize?): Unit = coroutineScope {
        val saver = settings.screensaver.first()
        _state.update { it.copy(logo = saver.logo) }
        if (saver.moveClock) {
            launch {
                while (true) {
                    mainDelay(CLOCK_TIME)
                    _state.update { it.copy(corner = it.corner.next(saver.logo)) }
                }
            }
        }
        while (true) {
            val libraries =
                when (val all = home.libraries()) {
                    is Outcome.Success ->
                        all.value.map { it.id }.filter { it !in saver.excludedLibraries }
                    is Outcome.Failure -> emptyList()
                }
            val pictures =
                if (libraries.isEmpty()) {
                    emptyList()
                } else {
                    val perLibrary = (BATCH + libraries.size - 1) / libraries.size
                    when (val answer = screensaver.pictures(libraries, saver.maxAge, perLibrary)) {
                        is Outcome.Success -> answer.value
                        is Outcome.Failure -> emptyList()
                    }
                }
            var shown = 0
            for (picture in choosePictures(pictures, screen.takeIf { saver.highResolution })) {
                val url = images.url(picture.backdrop, Picture.Backdrop) ?: continue
                _state.update {
                    it.copy(
                        slide =
                            SaverSlide(url, images.url(picture.logo, Picture.Logo), picture.name),
                    )
                }
                shown++
                mainDelay(PICTURE_TIME)
            }
            // Nothing to show (no answer, no title): the current picture stays and the next batch
            // comes later.
            if (shown == 0) mainDelay(PICTURE_TIME)
        }
    }

    companion object {
        const val PICTURE_TIME = 30_000L
        const val CLOCK_TIME = 5 * 60_000L

        /** About 30 minutes of pictures. */
        const val BATCH = 60
    }
}

/**
 * The TV's screen mode in pixels (3840 × 2160 on a 4K TV), whatever the app's own resolution; null
 * when unknown.
 */
@Composable internal expect fun screenMode(): IntSize?

/**
 * The screensaver with its pictures, for as long as it is composed and its screen is in front, on a
 * model that [newModel] makes.
 */
@Composable
internal fun Screensaver(newModel: () -> ScreensaverModel) {
    val screen = screenMode()
    val model = remember { newModel() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(model, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { model.run(screen) }
    }
    val state by model.state.collectAsState()
    ScreensaverScreen(state)
}

/**
 * What Android's screensaver reads before it shows pictures. In a process started for it, nobody is
 * signed in yet: [signIn] opens the account the app opens at start ("Sign in automatically"); with
 * none, it shows no pictures.
 */
@Inject
internal class SystemScreensaverModel(
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
) {
    val animations = settings.animations
    val display = settings.display
    val account = accounts.currentAccount

    suspend fun signIn() {
        if (accounts.currentAccount.value != null) return
        accounts
            .lastAccount()
            ?.let { autoSignInAccount(accounts, settings, it) }
            ?.let { accounts.open(it) }
    }
}

/**
 * Root of Android's screensaver (a DreamService), with the app's [graph]: the app's screensaver
 * with the app's settings, shown once Settings › Display and the animations are read.
 */
@Composable
fun SystemScreensaver(graph: UiGraph) {
    val model = remember { graph.systemScreensaver }
    val animations by model.animations.collectAsState(null)
    val display by model.display.collectAsState(null)
    val account by model.account.collectAsState()
    LaunchedEffect(model) { model.signIn() }
    ProvideTextStyles {
        ProvideMotion(animations ?: Animations.Normal) {
            CompositionLocalProvider(LocalDisplay provides (display ?: DisplaySettings())) {
                ScreensaverHost(display != null && animations != null) {
                    key(account) { Screensaver { graph.screensaver } }
                }
            }
        }
    }
}

/**
 * Shows [content] over the screen while [shown], as AnSaverNorm and AnSaverMin draw it: black
 * covers the screen, then [content] fades in; it fades out as a whole. While it fades out it stays
 * composed.
 */
@Composable
internal fun ScreensaverHost(shown: Boolean, content: @Composable () -> Unit) {
    val motion = LocalMotion.current
    val black = remember { Animatable(0f) }
    val inside = remember { Animatable(0f) }
    var composed by remember { mutableStateOf(false) }
    LaunchedEffect(shown) {
        if (shown) {
            composed = true
            black.animateTo(1f, motion.spec(ease(AnSaver.NORMAL_BLACK)))
            inside.animateTo(1f, motion.spec(ease(AnSaver.NORMAL_IN)))
        } else if (composed) {
            black.animateTo(0f, motion.spec(ease(AnSaver.NORMAL_OUT)))
            inside.snapTo(0f)
            composed = false
        }
    }
    if (!composed) return
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = black.value }.background(Color.Black)) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = inside.value }) { content() }
    }
}

/**
 * A full-screen picture with the clock in a corner and, with "Show the logo", the title's logo
 * bottom left, or its name when it has no logo (boards Saver1, SaverNoLogo, SaverNoTitle). A new
 * slide loads unseen, then replaces the old one at once once its picture and its logo (or the news
 * that it has none) are there (HandBehave). The clock in its new corner fades in over the old one
 * (AnSaverNorm).
 */
@Composable
internal fun ScreensaverScreen(state: ScreensaverUiState) {
    var shown by remember { mutableStateOf<SaverSlide?>(null) }
    val next = state.slide
    Box(Modifier.fillMaxSize().background(Colors.Background)) {
        listOfNotNull(shown, next.takeIf { it != shown }).forEach { slide ->
            key(slide) {
                var picture by remember { mutableStateOf(false) }
                var logo by remember { mutableStateOf(!state.logo || slide.logo == null) }
                if (slide == next && slide != shown && picture && logo) SideEffect { shown = slide }
                val seen = Modifier.alpha(if (slide == shown) 1f else 0f)
                AsyncImage(
                    slide.picture,
                    null,
                    Modifier.fillMaxSize().then(seen),
                    contentScale = ContentScale.Crop,
                    onSuccess = { picture = true },
                )
                // Above the shades and the clock. A slide comes whole: its logo does not fade in
                // late.
                if (state.logo) {
                    Box(
                        Modifier.zIndex(1f)
                            .then(seen)
                            .align(Alignment.BottomStart)
                            .padding(start = 96.bp, bottom = 84.bp),
                    ) {
                        var failed by remember { mutableStateOf(false) }
                        if (slide.logo != null && !failed) {
                            CompositionLocalProvider(LocalMotion provides Motion.None) {
                                Logo(
                                    slide.logo,
                                    slide.name,
                                    720,
                                    200,
                                    {
                                        failed = true
                                        logo = true
                                    },
                                    shadow = Type.SaverTitle.shadow,
                                    onLoaded = { logo = true },
                                )
                            }
                        } else {
                            BasicText(
                                slide.name,
                                Modifier.widthIn(max = 1320.bp),
                                style = Type.SaverTitle,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        if (state.logo)
            Box(
                Modifier.fillMaxSize().drawBehind {
                    cssGradient(
                        0f,
                        0f to Colors.SaverLogoShade,
                        0.22f to Colors.SaverLogoShadeMiddle,
                        0.42f to Color.Transparent,
                    )
                },
            )
        Crossfade(
            state.corner,
            { it },
            LocalMotion.current.normalCrossing(AnSaver.NORMAL_CLOCK),
            Modifier.fillMaxSize(),
        ) { corner ->
            Box(
                Modifier.fillMaxSize().drawBehind {
                    cssGradient(
                        corner.shadeAngle,
                        0f to Colors.SaverClockShade,
                        0.22f to Color.Transparent,
                    )
                },
            ) {
                BasicText(
                    timeText(minuteOfDay()),
                    Modifier.align(corner.alignment)
                        .padding(horizontal = 96.bp)
                        .padding(top = 60.bp, bottom = 84.bp),
                    style = Type.SaverClock,
                    maxLines = 1,
                )
            }
        }
    }
}

private val ClockCorner.alignment: Alignment
    get() =
        when (this) {
            ClockCorner.TopRight -> Alignment.TopEnd
            ClockCorner.BottomRight -> Alignment.BottomEnd
            ClockCorner.BottomLeft -> Alignment.BottomStart
            ClockCorner.TopLeft -> Alignment.TopStart
        }

/**
 * The CSS angle of the shade behind the clock: darkest in the clock's corner (SaverTL, SaverBR).
 */
private val ClockCorner.shadeAngle: Float
    get() =
        when (this) {
            ClockCorner.TopRight -> 200f
            ClockCorner.BottomRight -> 340f
            ClockCorner.BottomLeft -> 20f
            ClockCorner.TopLeft -> 160f
        }

/** CSS linear-gradient([angle]deg, [stops]) over the whole box. */
private fun DrawScope.cssGradient(angle: Float, vararg stops: Pair<Float, Color>) {
    val radians = angle * PI.toFloat() / 180f
    val direction = Offset(sin(radians), -cos(radians))
    val half = (abs(size.width * direction.x) + abs(size.height * direction.y)) / 2
    drawRect(
        Brush.linearGradient(
            *stops,
            start = center - direction * half,
            end = center + direction * half,
        ),
    )
}
