package dev.naison.crossfin.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.network.NetworkHeaders
import coil3.network.httpHeaders
import coil3.request.ImageRequest
import dev.naison.crossfin.core.MediaSegment
import dev.naison.crossfin.core.SegmentKind
import dev.naison.crossfin.core.TranscodeReason
import dev.naison.crossfin.core.Trickplay
import dev.naison.crossfin.core.TrickplayPicture
import dev.naison.crossfin.core.picture
import dev.naison.crossfin.ui.design.AnStep
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.ItemImage
import dev.naison.crossfin.ui.design.LocalKeys
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.RingColors
import dev.naison.crossfin.ui.design.ScreenMargin
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.animationDelay
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.durationText
import dev.naison.crossfin.ui.design.ease
import dev.naison.crossfin.ui.design.episodeLine
import dev.naison.crossfin.ui.design.focusClick
import dev.naison.crossfin.ui.design.focusRing
import dev.naison.crossfin.ui.design.isRepeat
import dev.naison.crossfin.ui.design.positionText
import dev.naison.crossfin.ui.design.spin
import dev.naison.crossfin.ui.design.unavailable
import dev.naison.crossfin.ui.design.withoutRing
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.player_chapter_playing
import dev.naison.crossfin.ui.resources.player_chapters
import dev.naison.crossfin.ui.resources.player_count
import dev.naison.crossfin.ui.resources.player_delay_max
import dev.naison.crossfin.ui.resources.player_delay_min
import dev.naison.crossfin.ui.resources.player_delay_reset
import dev.naison.crossfin.ui.resources.player_dismiss
import dev.naison.crossfin.ui.resources.player_keep_watching
import dev.naison.crossfin.ui.resources.player_play_now
import dev.naison.crossfin.ui.resources.player_skip_ad
import dev.naison.crossfin.ui.resources.player_skip_credits
import dev.naison.crossfin.ui.resources.player_skip_intro
import dev.naison.crossfin.ui.resources.player_skip_preview
import dev.naison.crossfin.ui.resources.player_skip_recap
import dev.naison.crossfin.ui.resources.player_still_stops
import dev.naison.crossfin.ui.resources.player_still_watching
import dev.naison.crossfin.ui.resources.player_stop
import dev.naison.crossfin.ui.resources.player_subtitle_delay
import dev.naison.crossfin.ui.resources.player_subtitles_loading
import dev.naison.crossfin.ui.resources.player_up_next
import dev.naison.crossfin.ui.resources.player_up_next_show
import dev.naison.crossfin.ui.resources.reason_anamorphic_video_not_supported
import dev.naison.crossfin.ui.resources.reason_audio_bit_depth_not_supported
import dev.naison.crossfin.ui.resources.reason_audio_bitrate_not_supported
import dev.naison.crossfin.ui.resources.reason_audio_channels_not_supported
import dev.naison.crossfin.ui.resources.reason_audio_codec_not_supported
import dev.naison.crossfin.ui.resources.reason_audio_is_external
import dev.naison.crossfin.ui.resources.reason_audio_profile_not_supported
import dev.naison.crossfin.ui.resources.reason_audio_sample_rate_not_supported
import dev.naison.crossfin.ui.resources.reason_container_bitrate_exceeds_limit
import dev.naison.crossfin.ui.resources.reason_container_not_supported
import dev.naison.crossfin.ui.resources.reason_direct_play_error
import dev.naison.crossfin.ui.resources.reason_interlaced_video_not_supported
import dev.naison.crossfin.ui.resources.reason_ref_frames_not_supported
import dev.naison.crossfin.ui.resources.reason_secondary_audio_not_supported
import dev.naison.crossfin.ui.resources.reason_stream_count_exceeds_limit
import dev.naison.crossfin.ui.resources.reason_subtitle_codec_not_supported
import dev.naison.crossfin.ui.resources.reason_unknown_audio_stream_info
import dev.naison.crossfin.ui.resources.reason_unknown_video_stream_info
import dev.naison.crossfin.ui.resources.reason_video_bit_depth_not_supported
import dev.naison.crossfin.ui.resources.reason_video_bitrate_not_supported
import dev.naison.crossfin.ui.resources.reason_video_codec_not_supported
import dev.naison.crossfin.ui.resources.reason_video_codec_tag_not_supported
import dev.naison.crossfin.ui.resources.reason_video_framerate_not_supported
import dev.naison.crossfin.ui.resources.reason_video_level_not_supported
import dev.naison.crossfin.ui.resources.reason_video_profile_not_supported
import dev.naison.crossfin.ui.resources.reason_video_range_type_not_supported
import dev.naison.crossfin.ui.resources.reason_video_resolution_not_supported
import dev.naison.crossfin.ui.resources.reason_video_rotation_not_supported
import dev.naison.crossfin.ui.resources.stats_audio_attributes
import dev.naison.crossfin.ui.resources.stats_audio_codec
import dev.naison.crossfin.ui.resources.stats_container
import dev.naison.crossfin.ui.resources.stats_direct_playing
import dev.naison.crossfin.ui.resources.stats_direct_streaming
import dev.naison.crossfin.ui.resources.stats_direct_streaming_info
import dev.naison.crossfin.ui.resources.stats_original_media
import dev.naison.crossfin.ui.resources.stats_play_method
import dev.naison.crossfin.ui.resources.stats_playback
import dev.naison.crossfin.ui.resources.stats_progress_speed
import dev.naison.crossfin.ui.resources.stats_reasons
import dev.naison.crossfin.ui.resources.stats_remuxing
import dev.naison.crossfin.ui.resources.stats_remuxing_info
import dev.naison.crossfin.ui.resources.stats_speed
import dev.naison.crossfin.ui.resources.stats_target_codecs
import dev.naison.crossfin.ui.resources.stats_transcoding
import dev.naison.crossfin.ui.resources.stats_transcoding_info
import dev.naison.crossfin.ui.resources.stats_video_attributes
import dev.naison.crossfin.ui.resources.stats_video_bit_depth
import dev.naison.crossfin.ui.resources.stats_video_codec
import dev.naison.crossfin.ui.resources.stats_video_colors
import dev.naison.crossfin.ui.resources.unit_bits
import dev.naison.crossfin.ui.resources.unit_decimal
import dev.naison.crossfin.ui.resources.unit_frames
import dev.naison.crossfin.ui.resources.unit_gigabytes
import dev.naison.crossfin.ui.resources.unit_kilobits
import dev.naison.crossfin.ui.resources.unit_kilobits_stats
import dev.naison.crossfin.ui.resources.unit_megabits
import dev.naison.crossfin.ui.resources.unit_percent
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Progress bar of the player (boards PlControls, PlSegAll, ScrubB): the track, the [scrub] point in
 * white 60 %, the played part in the focus gradient, each segment in its colour, the chapter marks,
 * and the knob. [focused]: the knob is the focus knob, at [scrub] while scrubbing, else at the
 * playing position.
 */
@Composable
fun ProgressBar(
    position: Duration,
    duration: Duration?,
    modifier: Modifier = Modifier,
    segments: List<MediaSegment> = emptyList(),
    chapters: List<Duration> = emptyList(),
    scrub: Duration? = null,
    focused: Boolean = false,
) {
    fun fraction(time: Duration) =
        if (duration == null || duration <= Duration.ZERO) 0f
        else (time / duration).toFloat().coerceIn(0f, 1f)
    Box(modifier.height(8.bp).fillMaxWidth()) {
        Canvas(Modifier.matchParentSize()) {
            val corner = CornerRadius(size.height / 2)
            clipPath(
                Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner)) },
            ) {
                drawRect(Colors.BarTrack)
                if (scrub != null)
                    drawRect(
                        Colors.BarScrub,
                        size = Size(size.width * fraction(scrub), size.height),
                    )
                val played = size.width * fraction(position)
                if (played > 0f)
                    drawRoundRect(
                        Brush.horizontalGradient(RingColors, 0f, played),
                        size = Size(played, size.height),
                        cornerRadius = corner,
                    )
                segments.forEach {
                    val start = size.width * fraction(it.start)
                    drawRect(
                        segmentColor(it.kind),
                        Offset(start, 0f),
                        Size(size.width * fraction(it.end) - start, size.height),
                    )
                }
                val mark = 3.bp.toPx()
                chapters
                    .filter { it > Duration.ZERO }
                    .forEach {
                        drawRect(
                            Color.Black,
                            Offset(size.width * fraction(it), 0f),
                            Size(mark, size.height),
                        )
                    }
            }
        }
        val knob = fraction(scrub ?: position)
        if (focused) {
            // Taller than the bar: the layout centres it on the bar.
            FocusKnob(Modifier.centredAt(knob).requiredSize(36.bp), glow = true)
        } else {
            Box(
                Modifier.centredAt(knob).requiredSize(18.bp).background(Color.White, CircleShape),
            )
        }
    }
}

/** Places the element with its centre at [fraction] of the width its parent gives it. */
private fun Modifier.centredAt(fraction: Float) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) {
        placeable.place((fraction * constraints.maxWidth - placeable.width / 2f).roundToInt(), 0)
    }
}

/** The knob of a slider that has the focus: the focus gradient around a white disc. */
@Composable
private fun FocusKnob(modifier: Modifier, glow: Boolean) {
    Box(
        modifier
            .then(
                if (glow)
                    Modifier.dropShadow(CircleShape, Shadow(radius = 36.bp, color = Colors.Glow))
                else Modifier,
            )
            .background(Brush.linearGradient(RingColors), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(22.bp)
                .background(Color.White, CircleShape)
                .border(3.bp, Color.Black, CircleShape),
        )
    }
}

/**
 * Left and Right on a slider: [onPress] with true for Right, and whether the key is held down;
 * [onRelease] when the key goes up.
 */
internal fun Modifier.onLeftRight(
    onPress: (right: Boolean, repeat: Boolean) -> Unit,
    onRelease: () -> Unit,
) = onKeyEvent {
    val right =
        when (it.key) {
            Key.DirectionRight -> true
            Key.DirectionLeft -> false
            else -> return@onKeyEvent false
        }
    when (it.type) {
        KeyEventType.KeyDown -> onPress(right, it.isRepeat())
        KeyEventType.KeyUp -> onRelease()
    }
    true
}

/** Board PlSegAll and HandScrub. */
private fun segmentColor(kind: SegmentKind) =
    when (kind) {
        SegmentKind.Recap -> Colors.SegmentRecap
        SegmentKind.Intro -> Colors.SegmentIntro
        SegmentKind.Ad -> Colors.SegmentAd
        SegmentKind.Preview -> Colors.SegmentPreview
        SegmentKind.Credits -> Colors.SegmentCredits
    }

/** The name of the chapter playing at [time], if it has one. */
internal fun chapterAt(chapters: List<ChapterOption>, time: Duration): String? =
    chapters.lastOrNull { it.start <= time }?.name

/**
 * Board ScrubB: the row of preview pictures above the bar, the centre one at [scrub], two on each
 * side [Scrub.step] pictures apart, none before the first or after the last (ScrubBStart,
 * ScrubBEnd); the chapter name above, the time below. At Normal one step slides the pictures one
 * place (AnStepNorm), unless the key is held.
 */
@Composable
internal fun BoxScope.ScrubRow(trickplay: Trickplay, scrub: Scrub, chapter: String?) {
    val motion = LocalMotion.current
    // The scrub and the step drawn last; the release of a held key changes the step alone.
    val keys = LocalKeys.current
    val before = remember { arrayOfNulls<Scrub>(1) }
    val running = remember { arrayOfNulls<StepSlide>(1) }
    // A step of one place by a key pressed, not held: the pictures start one place away, or from
    // where a step still running has brought them.
    val slide =
        remember(scrub.index) {
            val last = before[0]
            val moved = last?.let { scrub.index - it.index }
            if (
                motion == Motion.Normal &&
                    !keys.held &&
                    last != null &&
                    scrub.step == last.step &&
                    (moved == scrub.step || moved == -scrub.step)
            ) {
                val carried = running[0]?.takeIf { !it.done }?.offset?.value ?: 0f
                StepSlide(((if (moved > 0) 1f else -1f) + carried).coerceIn(-2f, 2f), last.index)
            } else {
                null
            }
        }
    SideEffect {
        before[0] = scrub
        running[0] = slide
    }
    if (slide != null) {
        LaunchedEffect(slide) {
            launch {
                animationDelay(AnStep.NORMAL_TIME)
                slide.timeChanged = true
            }
            slide.offset.animateTo(0f, ease(AnStep.NORMAL))
            slide.done = true
        }
    }
    if (slide != null && !slide.done) {
        SlidingPictures(trickplay, scrub, slide)
    } else {
        for (place in -2..2) {
            val index = scrub.index + place * scrub.step
            if (index !in 0 until trickplay.count) continue
            val centre = place == 0
            // A place left out at the start or the end of the video does not move the others.
            key(place) {
                Box(
                    Modifier.offset(PLACE_X[place + 2].bp, if (centre) 570.bp else 599.bp)
                        .size(if (centre) 520.bp else 416.bp, if (centre) 292.bp else 234.bp)
                        .then(
                            if (centre) Modifier.centreShadow()
                            else Modifier.alpha(AnStep.NORMAL_DIM),
                        )
                        .clip(Corners.Card)
                        .background(Colors.PreviewBox)
                        .then(
                            if (centre) Modifier.border(3.bp, Color.White, Corners.Card)
                            else Modifier,
                        ),
                ) {
                    PreviewPicture(trickplay, index, Modifier.fillMaxSize())
                }
            }
        }
    }
    if (chapter != null) {
        BasicText(
            chapter,
            Modifier.offset(480.bp, 526.bp).width(960.bp),
            style = Type.ScrubChapter.copy(textAlign = TextAlign.Center),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    val timeIndex = if (slide != null && !slide.timeChanged) slide.fromIndex else scrub.index
    BasicText(
        positionText(trickplay.interval * timeIndex),
        Modifier.offset(760.bp, 872.bp).width(400.bp),
        style = Type.ScrubTime.copy(textAlign = TextAlign.Center),
    )
}

/** One step of the preview pictures: [offset] places from where they end, from ±1 to 0. */
@Stable
private class StepSlide(from: Float, val fromIndex: Int) {
    val offset = Animatable(from)
    var timeChanged by mutableStateOf(false)
    var done by mutableStateOf(false)
}

/**
 * The pictures during a step (AnStepNorm): each laid out once at 416 × 234 px on its place and
 * moved in its layer; the one at the middle grows to 520 × 292 and is opaque, the others are at 55
 * %. The white frame and its shadow stay in the middle.
 */
@Composable
private fun BoxScope.SlidingPictures(trickplay: Trickplay, scrub: Scrub, slide: StepSlide) {
    Box(Modifier.offset(700.bp, 570.bp).size(520.bp, 292.bp).centreShadow())
    for (place in -4..4) {
        val index = scrub.index + place * scrub.step
        if (index !in 0 until trickplay.count) continue
        Box(
            Modifier.offset((placeCentre(place.toFloat()) / 2 - 104).dp, 599.bp)
                .size(416.bp, 234.bp)
                .graphicsLayer {
                    val at = place + slide.offset.value
                    val nearMiddle = (1 - abs(at)).coerceAtLeast(0f)
                    translationX = ((placeCentre(at) - placeCentre(place.toFloat())) / 2).dp.toPx()
                    val scale = 1 + (CENTRE_SCALE - 1) * nearMiddle
                    scaleX = scale
                    scaleY = scale
                    alpha = AnStep.NORMAL_DIM + (1 - AnStep.NORMAL_DIM) * nearMiddle
                }
                .clip(Corners.Card)
                .background(Colors.PreviewBox),
        ) {
            PreviewPicture(trickplay, index, Modifier.fillMaxSize())
        }
    }
    Box(
        Modifier.offset(700.bp, 570.bp)
            .size(520.bp, 292.bp)
            .border(3.bp, Color.White, Corners.Card),
    )
}

private fun Modifier.centreShadow() =
    dropShadow(
        Corners.Card,
        Shadow(
            radius = 40.bp,
            color = Colors.WindowShadow,
            offset = DpOffset(0.bp, 12.bp),
        ),
    )

/** Left edge of each place of the row, board px: two pictures, the centre one, two pictures. */
private val PLACE_X = intArrayOf(-172, 264, 700, 1240, 1676)

/**
 * Centre of the picture at [place] (between places while it slides; off screen beyond ±3), board
 * px.
 */
private fun placeCentre(place: Float): Float {
    val centres = floatArrayOf(-400f, 36f, 472f, 960f, 1448f, 1884f, 2320f)
    val at = (place + 3).coerceIn(0f, 6f)
    val i = at.toInt().coerceAtMost(5)
    return centres[i] + (centres[i + 1] - centres[i]) * (at - i)
}

/** 520 / 416: the middle picture's size against the others'. */
private const val CENTRE_SCALE = 1.25f

/** Board ScrubBNone: without preview pictures, the chapter name and the time just above the bar. */
@Composable
internal fun BoxScope.ScrubTexts(time: Duration, chapter: String?) {
    if (chapter != null) {
        BasicText(
            chapter,
            Modifier.offset(360.bp, 878.bp).width(1200.bp),
            style = Type.ScrubChapter.copy(textAlign = TextAlign.Center),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    BasicText(
        positionText(time),
        Modifier.offset(660.bp, 910.bp).width(600.bp),
        style = Type.ScrubTime.copy(textAlign = TextAlign.Center),
    )
}

/**
 * Picture [index] of [trickplay], cut out of its sheet. The sheet is decoded no larger than the
 * centre picture needs (all slots share that one size, so one decode per sheet), which also keeps
 * it under Coil's 4096 px limit for most grids. The crop does not depend on the decoded size: see
 * [drawTrickplayPicture].
 *
 * Memory: one decoded sheet per sheet on screen. The five pictures of the row come from at most
 * five sheets, usually one or two; a 10 × 10 sheet of 320 × 180 pictures is 23 MB decoded, so 46 MB
 * usually, 115 MB at worst, within Coil's memory cache, which drops the oldest beyond its own
 * limit.
 */
@Composable
private fun PreviewPicture(trickplay: Trickplay, index: Int, modifier: Modifier) {
    val picture = trickplay.picture(index)
    val shown = with(LocalDensity.current) { 520.bp.roundToPx() }
    val width = minOf(trickplay.width, shown)
    val height = width * trickplay.height / trickplay.width
    val request =
        ImageRequest.Builder(LocalPlatformContext.current)
            .data(picture.url)
            .httpHeaders(
                NetworkHeaders.Builder()
                    .set("Authorization", trickplay.authorization.reveal())
                    .build(),
            )
            .size(trickplay.columns * width, trickplay.rows * height)
            .build()
    val sheet = rememberAsyncImagePainter(request)
    Canvas(modifier) {
        if (sheet.intrinsicSize == Size.Unspecified) return@Canvas
        drawTrickplayPicture(sheet, trickplay, picture)
    }
}

/**
 * Draws [picture] of [trickplay] from [sheet] to fill this area. The server pads every sheet to the
 * full grid of columns × rows, so the picture is found by proportion: right whatever size the sheet
 * was decoded at.
 */
internal fun DrawScope.drawTrickplayPicture(
    sheet: Painter,
    trickplay: Trickplay,
    picture: TrickplayPicture,
) {
    val column = picture.x / trickplay.width
    val row = picture.y / trickplay.height
    clipRect {
        translate(-column * size.width, -row * size.height) {
            with(sheet) { draw(Size(trickplay.columns * size.width, trickplay.rows * size.height)) }
        }
    }
}

/**
 * Board PlayerChapters: "Chapters" and "11 of 27", then the chapter cards. Focus comes in on the
 * chapter playing, which starts the row. [onFocus]: the row has the focus, so the controls move up.
 */
@Composable
internal fun ChaptersRow(
    chapters: List<ChapterOption>,
    position: () -> Duration,
    onChoose: (Duration) -> Unit,
    onFocus: (Boolean) -> Unit,
    modifier: Modifier,
) {
    // -1: the position is before the first chapter.
    val playing by
        remember(chapters) { derivedStateOf { chapters.indexOfLast { it.start <= position() } } }
    // The chapter playing when the row shows, else the first one: the row starts with it and the
    // focus comes in on it.
    val start = remember { playing.coerceAtLeast(0) }
    var focusedIndex by remember { mutableIntStateOf(start) }
    val first = remember { FocusRequester() }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = start)
    Column(modifier.onFocusChanged { onFocus(it.hasFocus) }) {
        Row(Modifier.padding(start = ScreenMargin)) {
            BasicText(
                stringResource(Res.string.player_chapters),
                Modifier.alignByBaseline(),
                style = Type.MenuTitle,
            )
            BasicText(
                stringResource(Res.string.player_count, focusedIndex + 1, chapters.size),
                Modifier.alignByBaseline().padding(start = 14.bp),
                style = Type.MenuDetail.copy(color = Colors.TextSecondary),
            )
        }
        LazyRow(
            // The row starts with the chapter playing: the one before it stays hidden, only the
            // focus ring has room.
            Modifier.padding(start = 80.bp, top = 20.bp).focusRestorer(first),
            state = list,
            contentPadding = PaddingValues(start = 16.bp, end = ScreenMargin),
            horizontalArrangement = Arrangement.spacedBy(20.bp),
        ) {
            itemsIndexed(chapters, key = { i, _ -> i }) { i, chapter ->
                ChapterCard(
                    chapter,
                    playing = i == playing,
                    onClick = { onChoose(chapter.start) },
                    modifier =
                        Modifier.then(if (i == start) Modifier.focusRequester(first) else Modifier)
                            .onFocusChanged { if (it.isFocused) focusedIndex = i },
                )
            }
        }
    }
}

@Composable
private fun ChapterCard(
    chapter: ChapterOption,
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier
            .focusClick(onClick, { focused = it }, enlarge = 1.06f)
            .semantics(mergeDescendants = true) { role = Role.Button }
            .width(256.bp),
        verticalArrangement = Arrangement.spacedBy(4.bp),
    ) {
        Box(
            Modifier.size(256.bp, 144.bp)
                .focusRing(focused, Corners.Card, ring = 6.bp)
                .background(Colors.ImageBox, Corners.Card),
        ) {
            ItemImage(
                chapter.image,
                ImageKind.Episode,
                Modifier.fillMaxSize().padding(3.bp),
                shape = Corners.Picture,
            )
        }
        Column(
            Modifier.padding(horizontal = 4.bp),
            verticalArrangement = Arrangement.spacedBy(2.bp),
        ) {
            BasicText(
                chapter.name.orEmpty(),
                style = Type.ChapterName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val time = positionText(chapter.start)
            BasicText(
                if (playing) stringResource(Res.string.player_chapter_playing, time) else time,
                style = Type.ChapterTime,
                maxLines = 1,
            )
        }
    }
}

/**
 * The Skip button of each segment kind (PlayerSkip, PlSkipRecap, PlSkipPreview, PlSkipCredits,
 * PlSkipAd).
 */
@Composable
internal fun skipText(kind: SegmentKind) =
    stringResource(
        when (kind) {
            SegmentKind.Intro -> Res.string.player_skip_intro
            SegmentKind.Recap -> Res.string.player_skip_recap
            SegmentKind.Preview -> Res.string.player_skip_preview
            SegmentKind.Credits -> Res.string.player_skip_credits
            SegmentKind.Ad -> Res.string.player_skip_ad
        },
    )

/**
 * Board PlayerSkip: bottom right ([OverlayBox]), as wide as its content, 60 px on each side, no
 * smallest width (HandNew6, PlSkipLong). It fills in white as its time goes.
 */
@Composable
internal fun SkipButtonView(
    skip: SkipButton,
    fill: () -> Float,
    onClick: () -> Unit,
    focus: FocusRequester,
) {
    FillButton(
        skipText(skip.kind),
        Icons.NextEpisode,
        fill,
        onClick,
        Modifier.focusRequester(focus),
        height = 64,
        minWidth = 0,
        padding = 60,
        textStyle = Type.Button,
        iconSize = 26.bp,
        gap = 12.bp,
        origin = TransformOrigin(1f, 1f),
    )
}

/**
 * Button whose white fill grows with [fill], read where it is drawn (Skip, "Play now" with a
 * countdown); null [fill] is a plain button, white when focused. Not focused, with a fill: dark
 * grey under the fill (PlEndDismiss).
 */
@Composable
private fun FillButton(
    text: String,
    icon: ImageVector,
    fill: (() -> Float)?,
    onClick: () -> Unit,
    modifier: Modifier,
    height: Int,
    minWidth: Int,
    padding: Int,
    textStyle: TextStyle,
    iconSize: Dp,
    gap: Dp,
    origin: TransformOrigin = TransformOrigin.Center,
) {
    var focused by remember { mutableStateOf(false) }
    @Composable
    fun Content(color: Color) =
        Row(
            Modifier.height((height - 6).bp).padding(horizontal = (padding - 3).bp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
        ) {
            Icon(icon, iconSize, color)
            BasicText(text, style = textStyle.copy(color = color), maxLines = 1, softWrap = false)
        }
    Box(
        modifier
            // The boards put the ring in a 4 px wrapper that takes room in the layout.
            .padding(4.bp)
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer {
                val s = if (focused) 1.06f else 1f
                scaleX = s
                scaleY = s
                transformOrigin = origin
            }
            .focusClick(onClick, { focused = it })
            .semantics { role = Role.Button }
            .height(height.bp)
            .widthIn(min = minWidth.bp)
            .focusRing(focused, Corners.Full, ring = 4.bp)
            .clip(Corners.Full)
            .background(
                when {
                    fill != null -> Colors.FillButtonRest
                    focused -> Colors.Text
                    else -> Color.Transparent
                },
            )
            .then(
                if (fill == null && !focused)
                    Modifier.border(2.bp, Colors.ButtonOutline, Corners.Full)
                else Modifier,
            )
            .padding(3.bp),
        contentAlignment = Alignment.Center,
    ) {
        Content(if (fill == null && focused) Color.Black else Colors.Text)
        if (fill != null) {
            Box(
                Modifier.matchParentSize()
                    .drawWithContent {
                        clipRect(right = size.width * fill()) { this@drawWithContent.drawContent() }
                    }
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Content(Color.Black)
            }
        }
    }
}

@Composable
private fun episodeLine(card: UpNext) =
    episodeLine(card.episode.seasonNumber, card.episode.number, card.episode.name).orEmpty()

/**
 * Boards PlEnd2a, PlEndDismiss, PlEndNoAuto, PlEndNoAutoDismiss: bottom right ([OverlayBox]),
 * during the end segment.
 */
@Composable
internal fun UpNextCard(
    card: UpNext,
    fill: () -> Float,
    actions: PlayerActions,
    focus: FocusRequester,
) {
    Column(
        Modifier.width(500.bp)
            .background(Colors.Menu, CARD_SHAPE)
            .border(1.bp, Colors.WindowBorder, CARD_SHAPE)
            .padding(20.bp),
        verticalArrangement = Arrangement.spacedBy(20.bp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.bp),
        ) {
            ItemImage(
                card.image,
                ImageKind.Episode,
                Modifier.size(192.bp, 108.bp),
                shape = RoundedCornerShape(12.bp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.bp)) {
                BasicText(stringResource(Res.string.player_up_next), style = Type.ChapterTime)
                BasicText(
                    episodeLine(card),
                    style = Type.UpNextTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                card.episode.runtime?.let { BasicText(durationText(it), style = Type.ChapterTime) }
            }
        }
        Row(
            Modifier.padding(start = 4.bp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.bp),
        ) {
            FillButton(
                stringResource(Res.string.player_play_now),
                Icons.Play,
                fill.takeIf { card.auto },
                actions::playNow,
                Modifier.focusRequester(focus),
                height = 54,
                minWidth = 208,
                padding = 24,
                textStyle = Type.SmallButton,
                iconSize = 20.bp,
                gap = 10.bp,
            )
            SmallButton(stringResource(Res.string.player_dismiss), actions::dismissUpNext)
        }
    }
}

/** "Dismiss" of the small card: outline, no fill; focused, white (PlEndDismiss). */
@Composable
private fun SmallButton(text: String, onClick: () -> Unit) =
    PlayerButton(
        onClick,
        Modifier,
        height = 54,
        padding = 24,
        rest = Color.Transparent,
        outline = Colors.ButtonOutline,
    ) {
        BasicText(text, style = Type.SmallButton.copy(color = it), maxLines = 1)
    }

/**
 * The player's buttons that are not the design system's: focused, ring, white fill, black content,
 * 1.06; else [rest] fill and an optional 2 px [outline]. A null [padding] is a circle as wide as
 * [height]. A button that cannot be used takes no focus and shows at 35 %, unless [dimmedOutline]
 * draws its own dimmed state.
 */
@Composable
internal fun PlayerButton(
    onClick: () -> Unit,
    modifier: Modifier,
    height: Int,
    padding: Int?,
    rest: Color,
    outline: Color?,
    enabled: Boolean = true,
    dimmedOutline: Color? = null,
    content: @Composable (Color) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier
            .unavailable(!enabled && dimmedOutline == null)
            .focusClick(onClick, { focused = it }, enabled, enlarge = 1.06f)
            .semantics { role = Role.Button }
            .height(height.bp)
            .then(if (padding == null) Modifier.width(height.bp) else Modifier)
            .focusRing(focused, Corners.Full, ring = 4.bp)
            .background(if (focused) Colors.Text else rest, Corners.Full)
            .then(
                when {
                    focused -> Modifier
                    !enabled && dimmedOutline != null ->
                        Modifier.border(2.bp, dimmedOutline, Corners.Full)
                    outline != null -> Modifier.border(2.bp, outline, Corners.Full)
                    else -> Modifier
                },
            )
            .padding(horizontal = (padding ?: 0).bp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        content(if (focused) Color.Black else Colors.Text)
    }
}

/** Boards EndFullA, EndFullADismiss: after the end of an item with no end segment. */
@Composable
internal fun FullUpNext(
    card: UpNext,
    fill: () -> Float,
    actions: PlayerActions,
    focus: FocusRequester,
) {
    FullScreenCard(
        card.image,
        stringResource(Res.string.player_up_next_show, card.show),
        episodeLine(card),
        card.episode.runtime?.let { durationText(it) },
    ) {
        FillButton(
            stringResource(Res.string.player_play_now),
            Icons.Play,
            fill.takeIf { card.auto },
            actions::playNow,
            Modifier.focusRequester(focus),
            height = 64,
            minWidth = 250,
            padding = 30,
            textStyle = Type.Button,
            iconSize = 24.bp,
            gap = 12.bp,
        )
        Button(
            stringResource(Res.string.player_dismiss),
            actions::dismissUpNext,
            size = ButtonSize.Window,
        )
    }
}

/** Board PlStill: full screen in place of the "Up next" card, focus on "Keep watching". */
@Composable
internal fun StillWatchingCard(
    still: StillWatching,
    actions: PlayerActions,
    focus: FocusRequester,
) {
    FullScreenCard(
        still.image,
        "${stringResource(Res.string.player_up_next_show, still.show)} · ${episodeLine(still.episode.seasonNumber, still.episode.number, still.episode.name).orEmpty()}",
        stringResource(Res.string.player_still_watching),
        stringResource(Res.string.player_still_stops, positionText(still.left)),
        gap = 24.bp,
    ) {
        Button(
            stringResource(Res.string.player_keep_watching),
            actions::keepWatching,
            Modifier.focusRequester(focus),
            size = ButtonSize.Window,
        )
        Button(
            stringResource(Res.string.player_stop),
            actions::stopWatching,
            size = ButtonSize.Window,
        )
    }
}

@Composable
private fun FullScreenCard(
    image: String?,
    above: String,
    title: String,
    below: String?,
    gap: Dp = 20.bp,
    buttons: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Colors.Background)) {
        if (image != null)
            AsyncImage(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(
            Modifier.fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Colors.EndCardLeft,
                        0.4f to Colors.EndCardLeftMiddle,
                        0.75f to Color.Transparent,
                    ),
                ),
        )
        Box(
            Modifier.fillMaxSize()
                .background(
                    Brush.verticalGradient(0.45f to Color.Transparent, 1f to Colors.EndCardBottom),
                ),
        )
        Column(
            Modifier.align(Alignment.BottomStart).padding(start = ScreenMargin, bottom = 96.bp),
            verticalArrangement = Arrangement.spacedBy(6.bp),
        ) {
            BasicText(above, style = Type.EndLine, maxLines = 1)
            BasicText(title, style = Type.EndTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (below != null) BasicText(below, style = Type.EndLine, maxLines = 1)
            Spacer(Modifier.height(26.bp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                buttons()
            }
        }
    }
}

/**
 * Board PlStats: top right, while "Playback statistics" is on. Lines without a value are left out.
 */
@Composable
internal fun BoxScope.StatsPanel(playback: PlaybackStats) {
    val stats = statsLines(playback, units())
    Column(
        Modifier.align(Alignment.TopEnd)
            .padding(top = 96.bp, end = ScreenMargin)
            .background(Colors.Menu, Corners.Window)
            .border(1.bp, Colors.WindowBorder, Corners.Window)
            .padding(start = 28.bp, top = 22.bp, end = 28.bp, bottom = 24.bp),
        verticalArrangement = Arrangement.spacedBy(2.bp),
    ) {
        @Composable
        fun Heading(text: String) =
            BasicText(text, Modifier.padding(bottom = 6.bp), style = Type.StatsHeading)

        @Composable
        fun Line(label: String, value: String?) {
            if (value == null) return
            Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) {
                BasicText(
                    label,
                    Modifier.width(210.bp),
                    style = Type.StatsLine.copy(color = Colors.TextSecondary),
                    maxLines = 1,
                )
                // Several lines only for the reasons, one per line.
                BasicText(value, style = Type.StatsLine, softWrap = false)
            }
        }
        Heading(stringResource(Res.string.stats_playback))
        val method =
            when (stats.method) {
                ShownMethod.DirectPlay -> Res.string.stats_direct_playing
                ShownMethod.Remux -> Res.string.stats_remuxing
                ShownMethod.DirectStream -> Res.string.stats_direct_streaming
                ShownMethod.Transcode -> Res.string.stats_transcoding
            }
        Line(stringResource(Res.string.stats_play_method), stringResource(method))
        Line(stringResource(Res.string.stats_speed), stats.speed)
        // jellyfin-web's playback info: what the server sends and why, once something is known of
        // it.
        if (
            stats.method != ShownMethod.DirectPlay &&
                (stats.targetCodecs != null || stats.reasons.isNotEmpty())
        ) {
            Spacer(Modifier.height(14.bp))
            val heading =
                when (stats.method) {
                    ShownMethod.Remux -> Res.string.stats_remuxing_info
                    ShownMethod.DirectStream -> Res.string.stats_direct_streaming_info
                    ShownMethod.DirectPlay,
                    ShownMethod.Transcode -> Res.string.stats_transcoding_info
                }
            Heading(stringResource(heading))
            Line(stringResource(Res.string.stats_target_codecs), stats.targetCodecs)
            Line(stringResource(Res.string.stats_progress_speed), stats.progress)
            Line(
                stringResource(Res.string.stats_reasons),
                stats.reasons.map { stringResource(it.text()) }.joinToString("\n").ifEmpty { null },
            )
        }
        Spacer(Modifier.height(14.bp))
        Heading(stringResource(Res.string.stats_original_media))
        Line(stringResource(Res.string.stats_container), stats.container)
        Line(stringResource(Res.string.stats_video_codec), stats.videoCodec)
        Line(stringResource(Res.string.stats_video_attributes), stats.videoAttributes)
        Line(stringResource(Res.string.stats_video_bit_depth), stats.videoBitDepth)
        Line(stringResource(Res.string.stats_video_colors), stats.videoColors)
        Line(stringResource(Res.string.stats_audio_codec), stats.audioCodec)
        Line(stringResource(Res.string.stats_audio_attributes), stats.audioAttributes)
    }
}

/** jellyfin-web's sentence for [this] (its strings keyed by the reason's name). */
private fun TranscodeReason.text() =
    when (this) {
        TranscodeReason.ContainerNotSupported -> Res.string.reason_container_not_supported
        TranscodeReason.VideoCodecNotSupported -> Res.string.reason_video_codec_not_supported
        TranscodeReason.AudioCodecNotSupported -> Res.string.reason_audio_codec_not_supported
        TranscodeReason.SubtitleCodecNotSupported -> Res.string.reason_subtitle_codec_not_supported
        TranscodeReason.AudioIsExternal -> Res.string.reason_audio_is_external
        TranscodeReason.SecondaryAudioNotSupported ->
            Res.string.reason_secondary_audio_not_supported
        TranscodeReason.VideoProfileNotSupported -> Res.string.reason_video_profile_not_supported
        TranscodeReason.VideoLevelNotSupported -> Res.string.reason_video_level_not_supported
        TranscodeReason.VideoResolutionNotSupported ->
            Res.string.reason_video_resolution_not_supported
        TranscodeReason.VideoBitDepthNotSupported -> Res.string.reason_video_bit_depth_not_supported
        TranscodeReason.VideoFramerateNotSupported ->
            Res.string.reason_video_framerate_not_supported
        TranscodeReason.RefFramesNotSupported -> Res.string.reason_ref_frames_not_supported
        TranscodeReason.AnamorphicVideoNotSupported ->
            Res.string.reason_anamorphic_video_not_supported
        TranscodeReason.InterlacedVideoNotSupported ->
            Res.string.reason_interlaced_video_not_supported
        TranscodeReason.AudioChannelsNotSupported -> Res.string.reason_audio_channels_not_supported
        TranscodeReason.AudioProfileNotSupported -> Res.string.reason_audio_profile_not_supported
        TranscodeReason.AudioSampleRateNotSupported ->
            Res.string.reason_audio_sample_rate_not_supported
        TranscodeReason.AudioBitDepthNotSupported -> Res.string.reason_audio_bit_depth_not_supported
        TranscodeReason.ContainerBitrateExceedsLimit ->
            Res.string.reason_container_bitrate_exceeds_limit
        TranscodeReason.VideoBitrateNotSupported -> Res.string.reason_video_bitrate_not_supported
        TranscodeReason.AudioBitrateNotSupported -> Res.string.reason_audio_bitrate_not_supported
        TranscodeReason.UnknownVideoStreamInfo -> Res.string.reason_unknown_video_stream_info
        TranscodeReason.UnknownAudioStreamInfo -> Res.string.reason_unknown_audio_stream_info
        TranscodeReason.DirectPlayError -> Res.string.reason_direct_play_error
        TranscodeReason.VideoRangeTypeNotSupported ->
            Res.string.reason_video_range_type_not_supported
        TranscodeReason.VideoCodecTagNotSupported -> Res.string.reason_video_codec_tag_not_supported
        TranscodeReason.StreamCountExceedsLimit -> Res.string.reason_stream_count_exceeds_limit
        TranscodeReason.VideoRotationNotSupported -> Res.string.reason_video_rotation_not_supported
    }

/** Numbers and units as the TV's language writes them. */
@Composable
internal fun units() =
    Units(
        decimal = stringResource(Res.string.unit_decimal),
        gigabytes = stringResource(Res.string.unit_gigabytes),
        megabits = stringResource(Res.string.unit_megabits),
        kilobits = stringResource(Res.string.unit_kilobits),
        statsKilobits = stringResource(Res.string.unit_kilobits_stats),
        frames = stringResource(Res.string.unit_frames),
        bits = stringResource(Res.string.unit_bits),
        percent = stringResource(Res.string.unit_percent),
    )

/** "0 ms", "+750 ms", "−500 ms" (boards PlDelay0, PlayerDelay, PlDelayNeg). */
internal fun delayText(delay: Duration): String {
    val ms = delay.inWholeMilliseconds
    return when {
        ms > 0 -> "+$ms"
        ms < 0 -> "−${-ms}"
        else -> "0"
    }
}

/**
 * Boards PlayerDelay, PlDelay0, PlDelayNeg: Left and Right on the slider move the delay at once
 * ([PlayerActions.moveSubtitleDelay]); Reset goes back to 0, dimmed at 0 (NavWin). [loading]:
 * "Loading subtitles…" at the left while the separate file of a track in the video file is on its
 * way (PlDelayLoad). [modifier]: on the panel ([MenuHost]).
 */
@Composable
internal fun BoxScope.DelayPanel(
    delay: Duration,
    loading: Boolean,
    actions: PlayerActions,
    delayLabel: String,
    modifier: Modifier,
) {
    val slider = remember { FocusRequester() }
    var sliderFocused by remember { mutableStateOf(false) }
    Column(
        Modifier.align(Alignment.BottomCenter)
            .padding(start = ScreenMargin, end = ScreenMargin, bottom = 54.bp)
            .fillMaxWidth()
            .then(modifier)
            .background(Colors.DelayPanel, Corners.Window)
            .border(1.bp, Colors.WindowBorder, Corners.Window)
            .padding(start = 32.bp, top = 24.bp, end = 32.bp, bottom = 20.bp),
        verticalArrangement = Arrangement.spacedBy(22.bp),
    ) {
        Box(Modifier.fillMaxWidth().height(56.bp)) {
            if (loading) {
                Row(
                    Modifier.align(Alignment.CenterStart).semantics {
                        liveRegion = LiveRegionMode.Polite
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.bp),
                ) {
                    LoadingArc()
                    BasicText(
                        stringResource(Res.string.player_subtitles_loading),
                        style = Type.DelayScale,
                    )
                }
            }
            Row(
                Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.bp),
            ) {
                BasicText(stringResource(Res.string.player_subtitle_delay), style = Type.DelayLabel)
                BasicText(delayLabel, style = Type.DelayValue)
            }
            val enabled = delay != Duration.ZERO
            PlayerButton(
                { actions.setSubtitleDelay(Duration.ZERO) },
                Modifier.align(Alignment.CenterEnd),
                height = 56,
                padding = 24,
                rest = Color.Transparent,
                outline = Colors.DelayResetOutline,
                enabled = enabled,
                dimmedOutline = Colors.MenuDivider,
            ) {
                BasicText(
                    stringResource(Res.string.player_delay_reset),
                    style = Type.Pill.copy(color = if (enabled) it else Colors.DelayResetDimmed),
                )
            }
        }
        Box(
            Modifier.fillMaxWidth()
                .height(36.bp)
                .focusRequester(slider)
                .withoutRing()
                .onFocusChanged { sliderFocused = it.isFocused }
                .onLeftRight(actions::moveSubtitleDelay, actions::subtitleDelayReleased)
                .focusable(),
        ) {
            val fraction = (delay / DELAY_MAX).toFloat()
            Canvas(Modifier.fillMaxSize()) {
                val bar = 8.bp.toPx()
                val top = 14.bp.toPx()
                drawRoundRect(
                    Colors.BarTrack,
                    Offset(0f, top),
                    Size(size.width, bar),
                    CornerRadius(bar / 2),
                )
                val centre = size.width / 2
                val end = centre + fraction * centre
                if (end != centre) {
                    val left = minOf(centre, end)
                    drawRect(
                        Brush.horizontalGradient(RingColors, left, maxOf(centre, end)),
                        Offset(left, top),
                        Size(abs(end - centre), bar),
                    )
                }
                drawRect(
                    Color.White,
                    Offset(centre - 1.bp.toPx(), 6.bp.toPx()),
                    Size(2.bp.toPx(), 24.bp.toPx()),
                )
            }
            FocusKnob(Modifier.centredAt((1 + fraction) / 2).size(36.bp), glow = sliderFocused)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText(
                stringResource(Res.string.player_delay_min),
                Modifier.width(120.bp),
                style = Type.DelayScale,
            )
            BasicText(
                "0",
                Modifier.width(120.bp),
                style = Type.DelayScale.copy(textAlign = TextAlign.Center),
            )
            BasicText(
                stringResource(Res.string.player_delay_max),
                Modifier.width(120.bp),
                style = Type.DelayScale.copy(textAlign = TextAlign.End),
            )
        }
    }
    LaunchedEffect(Unit) {
        withFrameNanos {}
        slider.requestFocus()
    }
}

/** The small spinner of PlDelayLoad: a grey three-quarter circle, 22 px, one turn in 1.1 s. */
@Composable
private fun LoadingArc() {
    Canvas(Modifier.size(22.bp).spin()) {
        // The board's 24-unit icon: radius 9, stroke 2.4.
        val stroke = size.width * 2.4f / 24
        val radius = size.width * 9f / 24
        drawArc(
            Colors.TextSecondary,
            startAngle = 0f,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

/** The track of a progress bar, for the download bar of Settings. */
internal val BAR_TRACK = Colors.BarTrack
private val CARD_SHAPE = RoundedCornerShape(22.bp)
