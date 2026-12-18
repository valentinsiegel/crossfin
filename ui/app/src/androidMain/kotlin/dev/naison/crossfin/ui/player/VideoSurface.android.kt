package dev.naison.crossfin.ui.player

import android.graphics.Color
import android.graphics.Typeface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView

@Composable
internal actual fun rememberEngineFactory(): () -> PlayerEngine {
    val context = LocalContext.current.applicationContext
    return remember(context) { { ExoPlayerEngine(context) } }
}

/**
 * The video on a SurfaceView, the only view that shows video at the panel's own resolution when the
 * interface is drawn at 1080p on a 4K TV (developer.android.com/media/media3/ui/surface). "Picture
 * fit" is Fit: the whole picture, black bars around it.
 */
@OptIn(UnstableApi::class)
@Composable
internal actual fun VideoSurface(engine: PlayerEngine, keepScreenOn: Boolean, modifier: Modifier) {
    val player = (engine as ExoPlayerEngine).player
    val context = LocalContext.current
    val frame = remember { AspectRatioFrameLayout(context).apply { resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT } }
    val surface = remember { SurfaceView(context) }
    DisposableEffect(player) {
        player.setVideoSurfaceView(surface)
        val listener = object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0) frame.setAspectRatio(videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height)
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.clearVideoSurfaceView(surface)
        }
    }
    AndroidView(
        factory = { ctx ->
            FrameLayout(ctx).apply {
                frame.addView(surface, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
                addView(frame, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER))
            }
        },
        modifier = modifier.fillMaxSize(),
        update = { it.keepScreenOn = keepScreenOn },
    )
}

@OptIn(UnstableApi::class)
@Composable
internal actual fun Subtitles(engine: PlayerEngine, raised: Boolean, modifier: Modifier) {
    val player = (engine as ExoPlayerEngine).player
    val context = LocalContext.current
    val view = remember { subtitleView(context) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onCues(cueGroup: CueGroup) = view.setCues(cueGroup.cues)
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    AndroidView(
        factory = { view },
        modifier = modifier.fillMaxSize(),
        update = { it.setBottomPaddingFraction((if (raised) PlaybackDefaults.SUBTITLE_BOTTOM_RAISED else PlaybackDefaults.SUBTITLE_BOTTOM) / BOARD_HEIGHT) },
    )
}

/** The default subtitle look (PlaybackDefaults): Noto Sans 500 at 40 board px, white, shadow, no box. */
@OptIn(UnstableApi::class)
private fun subtitleView(context: android.content.Context) = SubtitleView(context).apply {
    val font = Typeface.Builder(context.assets, "composeResources/dev.naison.crossfin.ui.resources/font/noto_sans.ttf")
        .setFontVariationSettings("'wght' 500")
        .build() ?: Typeface.DEFAULT
    setApplyEmbeddedStyles(false)
    setApplyEmbeddedFontSizes(false)
    setStyle(CaptionStyleCompat(Color.WHITE, Color.TRANSPARENT, Color.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW, Color.BLACK, font))
    // 1 board px is 0.5 dp.
    setFixedTextSize(TypedValue.COMPLEX_UNIT_DIP, PlaybackDefaults.SUBTITLE_TEXT_SIZE / 2f)
}

private const val BOARD_HEIGHT = 1080f
