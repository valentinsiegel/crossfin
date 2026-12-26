@file:OptIn(UnstableApi::class)

package dev.naison.crossfin.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.Gravity
import android.view.SurfaceView
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.SubtitleView
import dev.naison.crossfin.core.PictureFit
import dev.naison.crossfin.core.SubtitleSettings
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.bp
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/**
 * The video on a SurfaceView, the only view that shows video at the panel's own resolution when the
 * interface is drawn at 1080p on a 4K TV (developer.android.com/media/media3/ui/surface). "Picture
 * fit" as jellyfin-androidtv's zoom modes (VideoManager.setZoom): Fit shows the whole picture with
 * black bars, Auto crop fills the screen and cuts the edges, Stretch fills it and changes the
 * picture's shape.
 */
@Composable
internal fun VideoSurface(
    engine: ExoPlayerEngine,
    keepScreenOn: Boolean,
    fit: PictureFit,
    modifier: Modifier = Modifier,
) {
    val player = engine.player
    // Phones and tablets: no status or navigation bar over the video. A swipe from an edge shows
    // them for a moment. The player is landscape only there (tablet rules); the orientation of
    // before comes back when it closes.
    val view = LocalView.current
    val touch = LocalTouch.current
    DisposableEffect(view, touch) {
        val activity = view.context.activity()
        val bars = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        bars?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        val orientation = activity?.requestedOrientation
        if (touch) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            bars?.show(WindowInsetsCompat.Type.systemBars())
            if (touch && orientation != null) activity.requestedOrientation = orientation
        }
    }
    AndroidView(
        factory = { context ->
            val frame = AspectRatioFrameLayout(context)
            val surface = SurfaceView(context)
            frame.addView(
                surface,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
            player.setVideoSurfaceView(surface)
            val listener =
                object : Player.Listener {
                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        if (videoSize.height > 0)
                            frame.setAspectRatio(
                                videoSize.width * videoSize.pixelWidthHeightRatio /
                                    videoSize.height,
                            )
                    }
                }
            player.addListener(listener)
            FrameLayout(context).apply {
                addView(
                    frame,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        Gravity.CENTER,
                    ),
                )
                tag = VideoViews(frame, surface, listener)
            }
        },
        modifier = modifier.fillMaxSize(),
        update = {
            it.keepScreenOn = keepScreenOn
            (it.tag as VideoViews).frame.resizeMode =
                when (fit) {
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

private class VideoViews(
    val frame: AspectRatioFrameLayout,
    val surface: SurfaceView,
    val listener: Player.Listener,
)

/**
 * The subtitles: the player's cues for a subtitle in the stream; for a separate file, the cues the
 * engine parsed, chosen at each frame at the playing position minus the delay.
 */
@Composable
internal fun Subtitles(
    engine: ExoPlayerEngine,
    bottom: Int,
    look: SubtitleSettings,
    modifier: Modifier = Modifier,
) {
    val player = engine.player
    var cues by remember { mutableStateOf(emptyList<Cue>()) }
    val external = engine.externalCues
    if (external == null) {
        DisposableEffect(player) {
            cues = stackCues(player.currentCues.cues)
            val listener =
                object : Player.Listener {
                    override fun onCues(cueGroup: CueGroup) {
                        cues = stackCues(cueGroup.cues)
                    }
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
                if (player.isPlaying) withFrameMillis {} else delay(PAUSED_CHECK)
                val time =
                    (player.currentPosition.milliseconds - engine.subtitleDelay).inWholeMicroseconds
                if (shown != null && time >= shown.from && time < shown.until) continue
                shown = timeline.at(time)
                cues = stackCues(shown.cues)
            }
        }
    }
    Box(modifier.fillMaxSize()) {
        val (images, texts) = cues.partition { it.bitmap != null }
        AndroidView({ SubtitleView(it) }, Modifier.fillMaxSize(), update = { it.setCues(images) })
        texts.forEach { TextCue(it, bottom, look) }
    }
}

/**
 * A text cue in the look of Settings, at the place the file gives it as Media3 reads it; [bottom]
 * when it gives none.
 */
@Composable
private fun TextCue(cue: Cue, bottom: Int, look: SubtitleSettings) {
    val text = cue.text?.toString()?.trim().orEmpty()
    if (text.isEmpty()) return
    val textSize = subtitleTextSize(look.size)
    SubtitleText(
        text,
        textSize.toFloat(),
        look.colour,
        look.background,
        Modifier.layout { measurable, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val share = if (cue.size == Cue.DIMEN_UNSET) 1f else cue.size
            val placeable = measurable.measure(Constraints(maxWidth = (width * share).roundToInt()))
            val x =
                if (cue.position == Cue.DIMEN_UNSET) {
                    (width - placeable.width) / 2f
                } else {
                    width * cue.position -
                        placeable.width * anchorShare(cue.positionAnchor, unset = 0.5f)
                }
            val y =
                when {
                    cue.line == Cue.DIMEN_UNSET -> height - bottom.bp.toPx() - placeable.height
                    cue.lineType == Cue.LINE_TYPE_NUMBER ->
                        cue.line * textSize.bp.toPx() * SUBTITLE_LINE_HEIGHT
                    else ->
                        height * cue.line -
                            placeable.height * anchorShare(cue.lineAnchor, unset = 0f)
                }
            layout(width, height) {
                placeable.place(
                    x.roundToInt().coerceIn(0, maxOf(0, width - placeable.width)),
                    y.roundToInt().coerceIn(0, maxOf(0, height - placeable.height)),
                )
            }
        },
    )
}

/** How much of a cue is before its anchor. */
private fun anchorShare(anchor: Int, unset: Float) =
    when (anchor) {
        Cue.ANCHOR_TYPE_START -> 0f
        Cue.ANCHOR_TYPE_MIDDLE -> 0.5f
        Cue.ANCHOR_TYPE_END -> 1f
        else -> unset
    }

/**
 * Cues at the bottom: with no line of their own (SubRip, most text subtitles), or with a line
 * counted from the bottom, as Media3 gives WebVTT cues with no line. Shown at the same time, such
 * as a dialogue and a sign, they are joined into one cue with no line, one under the other, in
 * their order.
 */
internal fun stackCues(cues: List<Cue>): List<Cue> {
    val (bottom, placed) =
        cues.partition {
            it.text != null &&
                it.bitmap == null &&
                (it.line == Cue.DIMEN_UNSET || (it.lineType == Cue.LINE_TYPE_NUMBER && it.line < 0))
        }
    if (bottom.isEmpty()) return cues
    // Line -1 is the last one, -2 the one above it.
    val text = bottom.sortedBy { it.line }.joinToString("\n") { it.text.toString() }
    return placed +
        bottom.first().buildUpon().setText(text).setLine(Cue.DIMEN_UNSET, Cue.TYPE_UNSET).build()
}

private val PAUSED_CHECK = 100.milliseconds

/** The activity that shows this context, null in a screensaver. */
internal tailrec fun Context.activity(): Activity? =
    this as? Activity ?: (this as? ContextWrapper)?.baseContext?.activity()
