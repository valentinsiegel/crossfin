package dev.naison.crossfin.ui.player

import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.util.TypedValue
import android.view.Gravity
import android.view.SurfaceView
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameMillis
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import dev.naison.crossfin.core.PictureFit
import dev.naison.crossfin.core.SubtitleSettings

/**
 * Test switch of debug builds: the player outputs no sound, for testing on a TV someone lives with.
 * Set once per process by the activity, which only does so when the app is debuggable.
 */
var silentPlayback = false

@Composable
internal actual fun rememberEngineFactory(): () -> PlayerEngine {
    val context = LocalContext.current.applicationContext
    return remember(context) { { ExoPlayerEngine(context, silentPlayback) } }
}

/**
 * The video on a SurfaceView, the only view that shows video at the panel's own resolution when the
 * interface is drawn at 1080p on a 4K TV (developer.android.com/media/media3/ui/surface). "Picture
 * fit" as jellyfin-androidtv's zoom modes (VideoManager.setZoom): Fit shows the whole picture with black bars,
 * Auto crop fills the screen and cuts the edges, Stretch fills it and changes the picture's shape.
 */
@OptIn(UnstableApi::class)
@Composable
internal actual fun VideoSurface(engine: PlayerEngine, keepScreenOn: Boolean, fit: PictureFit, modifier: Modifier) {
    val player = (engine as ExoPlayerEngine).player
    AndroidView(
        factory = { context ->
            val frame = AspectRatioFrameLayout(context)
            val surface = SurfaceView(context)
            frame.addView(surface, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            player.setVideoSurfaceView(surface)
            val listener = object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    if (videoSize.height > 0) frame.setAspectRatio(videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height)
                }
            }
            player.addListener(listener)
            FrameLayout(context).apply {
                addView(frame, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER))
                tag = VideoViews(frame, surface, listener)
            }
        },
        modifier = modifier.fillMaxSize(),
        update = {
            it.keepScreenOn = keepScreenOn
            (it.tag as VideoViews).frame.resizeMode = when (fit) {
                PictureFit.Fit -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                PictureFit.AutoCrop -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                PictureFit.Stretch -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            }
        },
        onRelease = {
            val views = it.tag as VideoViews
            player.removeListener(views.listener)
            player.clearVideoSurfaceView(views.surface)
        },
    )
}

@OptIn(UnstableApi::class)
private class VideoViews(val frame: AspectRatioFrameLayout, val surface: SurfaceView, val listener: Player.Listener)

/**
 * The subtitles: the player's cues for a subtitle in the stream; for a separate file, the cues the engine
 * parsed, chosen at each frame at the playing position minus the delay.
 */
@OptIn(UnstableApi::class)
@Composable
internal actual fun Subtitles(engine: PlayerEngine, bottom: Int, look: SubtitleSettings, modifier: Modifier) {
    val exo = engine as ExoPlayerEngine
    val player = exo.player
    val context = LocalContext.current
    val view = remember { subtitleView(context) }
    val external = exo.externalCues
    if (external == null) {
        DisposableEffect(player) {
            view.setCues(stackCues(player.currentCues.cues))
            val listener = object : Player.Listener {
                override fun onCues(cueGroup: CueGroup) = view.setCues(stackCues(cueGroup.cues))
            }
            player.addListener(listener)
            onDispose { player.removeListener(listener) }
        }
    } else {
        LaunchedEffect(external) {
            val timeline = CueTimeline(external)
            var shown: CueTimeline.Shown? = null
            while (true) {
                // Each frame while playing; while paused, often enough to follow a seek.
                if (player.isPlaying) withFrameMillis { } else delay(PAUSED_CHECK)
                val time = (player.currentPosition.milliseconds - exo.subtitleDelay).inWholeMicroseconds
                if (shown != null && time >= shown.from && time < shown.until) continue
                shown = timeline.at(time)
                view.setCues(stackCues(shown.cues))
            }
        }
    }
    AndroidView(
        factory = { view },
        modifier = modifier.fillMaxSize(),
        update = {
            it.setBottomPaddingFraction(bottom / BOARD_HEIGHT)
            it.setLook(look)
        },
    )
}

/**
 * Cues with no line of their own (SubRip, most text subtitles) are all drawn at the bottom, over each
 * other, by Media3. Shown at the same time, such as a dialogue and a sign, they are joined into one cue,
 * one under the other, in their order.
 */
@OptIn(UnstableApi::class)
internal fun stackCues(cues: List<Cue>): List<Cue> {
    val (bottom, placed) = cues.partition { it.line == Cue.DIMEN_UNSET && it.bitmap == null && it.text != null }
    if (bottom.size < 2) return cues
    val text = SpannableStringBuilder()
    bottom.forEachIndexed { i, cue ->
        if (i > 0) text.append('\n')
        text.append(cue.text)
    }
    return placed + bottom.first().buildUpon().setText(text).build()
}

/** The text subtitles in Noto Sans 500, with a shadow; their size, colour and box are those of [setLook]. */
@OptIn(UnstableApi::class)
private fun subtitleView(context: android.content.Context) = SubtitleView(context).apply {
    setApplyEmbeddedStyles(false)
    setApplyEmbeddedFontSizes(false)
    tag = Typeface.Builder(context.assets, "composeResources/dev.naison.crossfin.ui.resources/font/noto_sans.ttf")
        .setFontVariationSettings("'wght' 500")
        .build() ?: Typeface.DEFAULT
}

/** The subtitle look of Settings ([subtitleTextSize], [subtitleColour], [subtitleBackground]). */
@OptIn(UnstableApi::class)
private fun SubtitleView.setLook(look: SubtitleSettings) {
    val font = tag as Typeface
    val text = subtitleColour(look.colour).toArgb()
    val box = subtitleBackground(look.background).toArgb()
    setStyle(CaptionStyleCompat(text, box, Color.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW, Color.BLACK, font))
    // 1 board px is 0.5 dp.
    setFixedTextSize(TypedValue.COMPLEX_UNIT_DIP, subtitleTextSize(look.size) / 2f)
}

private const val BOARD_HEIGHT = 1080f

private val PAUSED_CHECK = 100.milliseconds
