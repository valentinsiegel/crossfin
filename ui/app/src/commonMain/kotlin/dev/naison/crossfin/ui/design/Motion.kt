package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import dev.naison.crossfin.core.Animations
import kotlin.coroutines.coroutineContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/*
 * Animations (HandNew8 to HandNew12). Rules every animation follows (HandNew10):
 * - only position, scale and opacity move, set in graphicsLayer { } (or a draw transform): no new
 *   layout. One exception: rows, the library grid and the Search results slide by animating their
 *   scroll position, which lays them out at every frame of the slide ([RowScroller]). Another: the
 *   island of a phone, small, grows and shrinks around its library picker ([AnPick]);
 * - two full-screen layers at most at the same time;
 * - 100 to 300 ms for the answer to a key;
 * - a key never waits: the running animation is cut and the new one starts from where things are;
 *   while a key is held, focus moves at once ([Keys.held]);
 * - nothing loops but loading and the carousel.
 *
 * How to add one: put its numbers in an object named after its board pair below, read the level with
 * LocalMotion.current (or currentValueOf(LocalMotion) in a Modifier.Node), and build its spec with
 * [spec] and [ease]. At Motion.None every spec is a snap, so the end state shows at once. A wait that
 * is part of an animation goes through [animationDelay], which follows the TV's animation scale.
 * Only a focus move made by an arrow key animates ([Keys.arrowJustPressed]); a focus the app gives
 * shows at once.
 */

/**
 * How much the screen moves: the "Animations" setting (Settings › Display), or [None] when the TV's
 * own animation scale is 0, whatever the setting says (HandNew10).
 */
enum class Motion {
    None,
    Minimal,
    Normal,
}

/**
 * The level in force. [Motion.None] where nothing provides one, so that screenshots and focus tests
 * see the end state at once; the app provides it with [ProvideMotion].
 */
val LocalMotion = staticCompositionLocalOf { Motion.None }

/**
 * Provides the level in force to [content]: [setting], or [Motion.None] while the TV's animation
 * scale is 0. A change of either applies at once. Also follows the keys, for [LocalKeys].
 */
@Composable
fun ProvideMotion(setting: Animations, content: @Composable () -> Unit) {
    val motion =
        when {
            systemAnimationsOff() -> Motion.None
            setting == Animations.Minimal -> Motion.Minimal
            else -> Motion.Normal
        }
    val keys = remember { Keys() }
    CompositionLocalProvider(LocalMotion provides motion, LocalKeys provides keys) {
        ProvideLoadingBand(motion) { Box(Modifier.onPreviewKeyEvent(keys::seen)) { content() } }
    }
}

/**
 * Whether the TV's own animation scale (Settings.Global.ANIMATOR_DURATION_SCALE) is 0. Follows
 * changes.
 */
@Composable internal expect fun systemAnimationsOff(): Boolean

/**
 * The keys pressed last, as [ProvideMotion] saw them. Where nothing provides one (screenshots and
 * focus tests), one that saw no key.
 */
internal val LocalKeys = staticCompositionLocalOf { Keys() }

/** What the keys pressed last mean for the animations. */
internal class Keys {
    private var arrowAt: TimeMark? = null
    private var swallowUp: Key? = null

    /**
     * Whether the key being pressed is held: the remote sends repeats. Focus then moves at once,
     * with no animation (HandNew10). Read when an animation starts.
     */
    var held = false
        private set

    /** Key downs so far: an animation that a key cuts watches it. */
    var presses by mutableIntStateOf(0)
        private set

    private var rowSlidePress = -1

    /**
     * Whether an arrow key was pressed just now: only a focus move it causes glides; one the app
     * makes shows at once.
     */
    fun arrowJustPressed() = arrowAt?.let { it.elapsedNow() < ARROW_MOVE } == true

    /** An arrow key pressed just now and not held: what it moves may glide. */
    fun arrowMove() = arrowJustPressed() && !held

    /**
     * The key pressed last slides a row: the ring and the sizes follow it in [AnRow.NORMAL]
     * (AnRowNorm).
     */
    fun rowSlides() {
        rowSlidePress = presses
    }

    /**
     * Milliseconds of a focus glide for the key pressed last: [AnRow.NORMAL] when it slides a row,
     * else [AnFocus.NORMAL]. Read in composition without observing [presses]: a later key does not
     * recompose the reader.
     */
    fun glideMillis() =
        if (rowSlidePress == Snapshot.withoutReadObservation { presses }) AnRow.NORMAL
        else AnFocus.NORMAL

    /** The release of [key] goes nowhere: its press was used to cut an animation. */
    fun swallowRelease(key: Key) {
        swallowUp = key
    }

    /** Notes [event]; true when it is a release to swallow. */
    fun seen(event: KeyEvent): Boolean {
        held = event.type == KeyEventType.KeyDown && event.isRepeat()
        if (event.type == KeyEventType.KeyUp && event.key == swallowUp) {
            swallowUp = null
            return true
        }
        if (event.type == KeyEventType.KeyDown) {
            presses++
            arrowAt = if (event.key in ARROWS) TimeSource.Monotonic.markNow() else null
        }
        return false
    }

    private companion object {
        val ARROWS =
            setOf(Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight)

        /**
         * Longer than the frame that applies the focus change, shorter than the time a screen takes
         * to load.
         */
        val ARROW_MOVE = 250.milliseconds
    }
}

/**
 * Waits [millis] on the main thread's clock. A plain delay() in a LaunchedEffect waits on a clock
 * of its own (Compose's dispatcher has none), which tests cannot move.
 */
suspend fun mainDelay(millis: Long) = withContext(Dispatchers.Main) { delay(millis) }

/**
 * [mainDelay] for a time that is part of an animation: it follows the TV's animation scale, as
 * Compose's animations do.
 */
suspend fun animationDelay(millis: Int) =
    mainDelay((millis * (coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f)).toLong())

/**
 * Runs an animation on real time, whatever the TV's animation scale (the carousel's slide time).
 */
object RealTime : MotionDurationScale {
    override val scaleFactor = 1f
}

/**
 * The curve of every animation: cubic-bezier(0.2, 0, 0, 1) (HandNew8). The linear ones use
 * LinearEasing.
 */
val Ease: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** A tween of [millis] on [Ease], after [delay]. */
fun <T> ease(millis: Int, delay: Int = 0): TweenSpec<T> = tween(millis, delay, Ease)

/**
 * The spec of this level: [normal] at Normal, [minimal] at Minimal. Null, and [Motion.None]: at
 * once. Example: `motion.spec(ease(AnToast.NORMAL_IN), ease(AnToast.MINIMAL_IN))`.
 */
fun <T> Motion.spec(
    normal: FiniteAnimationSpec<T>?,
    minimal: FiniteAnimationSpec<T>? = null,
): FiniteAnimationSpec<T> =
    when (this) {
        Motion.Normal -> normal
        Motion.Minimal -> minimal
        Motion.None -> null
    } ?: snap()

/*
 * The numbers of each animation, read on its boards' CSS @keyframes (appendix of the design changes).
 * One object per board pair An<Name>Min / An<Name>Norm. Milliseconds unless said; MINIMAL_* for the
 * Minimal level, NORMAL_* for Normal. A level with no number: at once.
 */

/** Focus (AnFocusMin, AnFocusNorm, HandNew8). Minimal: ring and size change at once. */
object AnFocus {
    /**
     * The ring glides to the new element; the old one shrinks to 1, the new one grows; the next
     * cards slide.
     */
    const val NORMAL = 220
}

/** Top-bar tabs (AnTabFocusMin, AnTabFocusNorm, HandNew12). Minimal: the pill jumps. */
object AnTabFocus {
    /** The pill and its ring glide to the new tab and take its width. */
    const val NORMAL = 220

    /** The labels change colour half-way. */
    const val NORMAL_LABEL = 110
}

/** Screen change (AnNavMin, AnNavNorm, HandNew8). */
object AnNav {
    /** Crossfade, both ways. */
    const val MINIMAL = 200

    /** Opening: the old screen grows to [NORMAL_OPEN_OUT_SCALE] and fades out. */
    const val NORMAL_OPEN_OUT = 150
    const val NORMAL_OPEN_OUT_SCALE = 1.06f

    /** Opening: the new screen starts later, fades in and grows from [NORMAL_OPEN_IN_SCALE]. */
    const val NORMAL_OPEN_IN_DELAY = 50
    const val NORMAL_OPEN_IN = 300
    const val NORMAL_OPEN_IN_SCALE = 0.94f

    /** Back: the screen left shrinks to [NORMAL_BACK_OUT_SCALE] and fades out. */
    const val NORMAL_BACK_OUT = 150
    const val NORMAL_BACK_OUT_SCALE = 0.94f

    /** Back: the other comes back from [NORMAL_BACK_IN_SCALE]. */
    const val NORMAL_BACK_IN_DELAY = 50
    const val NORMAL_BACK_IN = 250
    const val NORMAL_BACK_IN_SCALE = 1.06f
}

/** Windows and menus (AnWinMin, AnWinNorm, AnWinKeyNorm, HandNew8, HandNew11). */
object AnWin {
    /** Dark layer and window fade in together, and out. */
    const val MINIMAL = 150

    /**
     * Opening: the dark layer fades in; the window grows from [NORMAL_IN_SCALE] in one movement.
     * AnWinNorm draws two (0.5 to 0.8, then to 1): the growth stops for a moment half-way.
     */
    const val NORMAL_IN = 260
    const val NORMAL_IN_SCALE = 0.5f

    /** Opening: the window is opaque half-way. */
    const val NORMAL_OPAQUE = 130

    /** Closing: back to [NORMAL_OUT_SCALE], fading, with the dark layer. */
    const val NORMAL_OUT = 180
    const val NORMAL_OUT_SCALE = 0.6f
}

/** Toast (AnToastMin, AnToastNorm, HandNew9). */
object AnToast {
    const val MINIMAL_IN = 200
    const val MINIMAL_OUT = 150

    /** Fades in and rises [NORMAL_RISE] board px. */
    const val NORMAL_IN = 200
    const val NORMAL_RISE = 16
    const val NORMAL_OUT = 150

    /** Time it stays, between fading in and out; also how long it shows with no animation. */
    const val STAY = 3_000
}

/**
 * OK pressed (AnPressMin, AnPressNorm, HandNew11). Minimal: no feedback, the action starts at once.
 */
object AnPress {
    /**
     * The focused element shrinks by [NORMAL_SHRINK] (a card: 1.08 to 1.03), comes back, then the
     * action starts.
     */
    const val NORMAL_DOWN = 60
    const val NORMAL_UP = 60
    const val NORMAL_SHRINK = 0.05f
}

/** A finger on an element (TbAnTouchButtons, TbAnTouchCards). */
object AnTouch {
    /** The disc grows from the finger. Minimal: the layer covers the element at once. */
    const val NORMAL_GROW = 300

    /** It fades when the finger leaves, at both levels. */
    const val FADE = 150
}

/**
 * Library picker of a phone's island (PhPickUpAnim). Minimal has no board: the island takes its new
 * size at once, the rest fades as a window ([AnWin.MINIMAL]).
 */
object AnPick {
    /** The island widens and rises, and the page behind dims. */
    const val NORMAL_OPEN = 400
    const val NORMAL_CLOSE = 300

    /** The list fades in once the island has room for it, and out first. */
    const val NORMAL_LIST_DELAY = 180
    const val NORMAL_LIST_IN = 300
    const val NORMAL_LIST_OUT = 120

    /** The island's own row changes: the old one fades out, the other in. */
    const val NORMAL_ROW_OUT = 120
    const val NORMAL_ROW_DELAY = 60
    const val NORMAL_ROW_IN = 240
}

/** Letter bubble of the tablet's letter rail (TbAnRailL, TbAnRailP), at both levels. */
object AnRail {
    const val IN = 100
    const val OUT = 150
}

/** Letter rail: the titles of the other letters (AnLetterMin, AnLetterNorm). Minimal: at once. */
object AnLetter {
    /** The veil fades in when a letter is chosen and when it changes. */
    const val NORMAL_IN = 150

    /** It fades out when the rail is left. */
    const val NORMAL_OUT = 400
}

/** "Mark as watched" button (AnWatchedMin, AnWatchedNorm). Minimal: the words change at once. */
object AnWatched {
    /** The old words fade out, then the new ones fade in, linearly. */
    const val NORMAL_OUT = 80
    const val NORMAL_IN = 120
}

/**
 * Carousel (AnHeroMin, AnHeroNorm, HandNew8). A slide lasts SLIDE_TIME in the app (owner's rule).
 */
object AnHero {
    /** Picture and texts crossfade together; the dots change at once. */
    const val MINIMAL = 300

    /** The texts fade out. */
    const val NORMAL_TEXT_OUT = 150

    /** The new picture fades in over the old one. */
    const val NORMAL_IMAGE = 600

    /** The picture grows to this, linearly, from its change to the end of its slide's crossfade. */
    const val NORMAL_ZOOM = 1.06f

    /**
     * The logo (or title) fades in and rises [NORMAL_RISE] board px, 250 to 550 ms after the
     * change.
     */
    const val NORMAL_TITLE_DELAY = 250
    const val NORMAL_TITLE = 300
    const val NORMAL_RISE = 16

    /** Then the metadata and the summary, the same way, 330 to 600 ms after the change. */
    const val NORMAL_META_DELAY = 330
    const val NORMAL_META = 270

    /** The dots take their new widths. */
    const val NORMAL_DOT = 250

    /**
     * A finger leaves the carousel: the slide goes on to its place, or back, at both levels. No
     * board.
     */
    const val SETTLE = 250
}

/** Loading (AnLoadMin, AnLoadNorm, HandNew8). Minimal: still placeholders. */
object AnLoad {
    /** The content fades in once. */
    const val MINIMAL = 200

    /**
     * A light band [NORMAL_BAND_WIDTH] board px wide crosses the placeholders from left to right in
     * [NORMAL_BAND], every [NORMAL_BAND_EVERY].
     */
    const val NORMAL_BAND = 1_100
    const val NORMAL_BAND_EVERY = 1_600
    const val NORMAL_BAND_WIDTH = 900

    /**
     * The top part fades in; [NORMAL_CARDS_DELAY] later the cards, from left to right,
     * [NORMAL_CARD_GAP] apart, each in [NORMAL_PART].
     */
    const val NORMAL_PART = 300
    const val NORMAL_CARDS_DELAY = 200
    const val NORMAL_CARD_GAP = 80

    /** When card [index] of a row starts to fade in. */
    fun cardDelay(index: Int) = NORMAL_CARDS_DELAY + NORMAL_CARD_GAP * index.coerceAtLeast(0)
}

/**
 * Search results (AnSearchMin, AnSearchNorm, HandNew12). Minimal: placeholders at once, results as
 * AnLoadMin.
 */
object AnSearch {
    /** The placeholders fade in over the hint. */
    const val NORMAL_PLACEHOLDERS = 150

    /** The result rows fade in [NORMAL_ROW_GAP] apart, each in [AnLoad.NORMAL_PART]. */
    const val NORMAL_ROW_GAP = 100
}

/** Row scrolling (AnRowMin, AnRowNorm, HandNew9). Minimal: the row jumps. */
object AnRow {
    /** The row slides by one card and the ring glides with it. */
    const val NORMAL = 250
}

/**
 * Vertical scrolling: Home, library grid, detail screens, lists (AnDownMin, AnDownNorm, HandNew9).
 * Minimal: the page jumps.
 */
object AnDown {
    const val NORMAL = 300
}

/**
 * Screensaver (AnSaverMin, AnSaverNorm). Minimal: it shows, its clock changes corner and it goes at
 * once.
 */
object AnSaver {
    /** Black covers the screen, then the picture and the clock fade in. */
    const val NORMAL_BLACK = 400
    const val NORMAL_IN = 600

    /** The clock in its new corner fades in over the old one. */
    const val NORMAL_CLOCK = 400

    /** A key: the screensaver fades out. */
    const val NORMAL_OUT = 200
}

/** Library tab, season, Settings category (AnTabMin, AnTabNorm, HandNew9). */
object AnTab {
    /** Old and new content crossfade. */
    const val MINIMAL = 200

    /**
     * The old content fades out; the new one starts [NORMAL_IN_DELAY] later, fades in and grows
     * from [NORMAL_IN_SCALE].
     */
    const val NORMAL_OUT = 150
    const val NORMAL_IN_DELAY = 50
    const val NORMAL_IN = 300
    const val NORMAL_IN_SCALE = 0.96f
}

/** A picture that arrives after its screen (AnImgMin, AnImgNorm, HandNew9). Minimal: at once. */
object AnImg {
    const val NORMAL = 200
}

/** On/off switch (AnSwitchMin, AnSwitchNorm, HandNew11). Minimal: it changes at once. */
object AnSwitch {
    /** The knob slides and its colour changes with it; "On" / "Off" changes at once. */
    const val NORMAL = 150
}

/**
 * Show detail, header of the focused episode (AnHeadMin, AnHeadNorm, HandNew11). Minimal: at once.
 */
object AnHead {
    /** The text crossfades. */
    const val NORMAL = 200
}

/** Marked as watched (AnMarkMin, AnMarkNorm, HandNew12). Minimal: at once. */
object AnMark {
    /** The check grows from [NORMAL_CHECK_SCALE] and fades in. */
    const val NORMAL_CHECK = 200
    const val NORMAL_CHECK_SCALE = 0.5f

    /** The rest (picture, title, progress bar, header text) crossfades. */
    const val NORMAL_REST = 150
}

/**
 * Search for servers (AnFindMin, AnFindNorm, HandNew12). Minimal: the result replaces the line at
 * once.
 */
object AnFind {
    /** The search line crossfades to the result line. */
    const val NORMAL_LINE = 150

    /** The choices fade in and grow from [NORMAL_CHOICE_SCALE], [NORMAL_CHOICE_GAP] apart. */
    const val NORMAL_CHOICE = 200
    const val NORMAL_CHOICE_SCALE = 0.9f
    const val NORMAL_CHOICE_GAP = 80
}

/**
 * Connecting to a server (AnConnectMin, AnConnectNorm, HandNew12). Minimal: the result replaces the
 * waiting state at once.
 */
object AnConnect {
    /** The waiting state and the result crossfade. */
    const val NORMAL = 200
}

/** Player controls (AnOsdMin, AnOsdNorm, HandNew9). */
object AnOsd {
    /**
     * They fade in and out; the subtitle changes place when they start to show and once they have
     * gone.
     */
    const val MINIMAL_IN = 200
    const val MINIMAL_OUT = 300

    /**
     * The top part slides down and the bottom part up [NORMAL_SLIDE] board px while they fade in;
     * out the reverse way.
     */
    const val NORMAL_IN = 250
    const val NORMAL_OUT = 300
    const val NORMAL_SLIDE = 24
}

/** Skip button and small "Up next" card (AnSkipMin, AnSkipNorm, HandNew9). */
object AnSkip {
    /** Fade in and out. */
    const val MINIMAL = 150

    /** Slides in from the right [NORMAL_SLIDE] board px while fading in; out the same way. */
    const val NORMAL_IN = 250
    const val NORMAL_OUT = 200
    const val NORMAL_SLIDE = 48
}

/**
 * Playback starts (AnPlayMin, AnPlayNorm, HandNew11). Minimal: the video replaces the loading
 * screen at once.
 */
object AnPlay {
    /** The video fades in over the loading screen. */
    const val NORMAL = 300
}

/**
 * Scrubbing starts and ends (AnScrubMin, AnScrubNorm, HandNew11). Minimal: the row replaces the
 * buttons at once, and back.
 */
object AnScrub {
    /**
     * The buttons fade out; the picture row fades in and rises [NORMAL_RISE] board px. End: the
     * reverse.
     */
    const val NORMAL = 200
    const val NORMAL_RISE = 24
}

/** One scrub step (AnStepMin, AnStepNorm, HandNew12). Minimal: the pictures jump one place. */
object AnStep {
    /**
     * The pictures slide one place; the middle one grows to 520 × 292 px, the others are at
     * [NORMAL_DIM].
     */
    const val NORMAL = 150
    const val NORMAL_DIM = 0.55f

    /** The time under the middle picture changes half-way. */
    const val NORMAL_TIME = 75
}

/**
 * Long player title (AnTitleMin, AnTitleNorm, HandNew11, HandNew14, PlTitleLong). Minimal: one line
 * ending with "…".
 */
object AnTitle {
    /**
     * After the controls show, it waits, then scrolls linearly to its end in [NORMAL_SCROLL]
     * whatever its length, and stays.
     */
    const val NORMAL_DELAY = 500
    const val NORMAL_SCROLL = 2_000

    /** Both edges fade over this part of the title's 1400 px box. */
    const val NORMAL_EDGE = 0.06f
}

/** Player loading and buffering (PlLoad2, PlBuffer). */
const val FLOW_CYCLE = 1_500

/** Small spinners, at both levels (SignServerSearch, AnFind*, AnConnect*): one turn, linear. */
const val SPINNER_TURN = 1_100
