package dev.naison.crossfin.ui.design

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import coil3.Image
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.transformations
import coil3.size.Size as CoilSize
import coil3.transform.Transformation
import kotlin.math.roundToInt

/*
 * Title logos of the detail screens (HandNew7). Every size and place of a logo title is in this file.
 */

/**
 * Removes the transparent rows and columns around a logo picture, its "empty margins"; pixels
 * almost transparent (anti-aliasing) count as empty. A picture with nothing visible is an error.
 */
internal expect val CropTransparentMargins: Transformation

/**
 * CSS filter: drop-shadow of [shadow] under [image] drawn at the element's size: the shadow has the
 * picture's shape.
 */
internal expect fun Modifier.imageShadow(image: Image?, shadow: Shadow): Modifier

/**
 * Logo picture from the server, empty margins cropped, at one board px per picture px, made smaller
 * to fit [maxWidth] × [maxHeight] board px. [onFailed]: no picture to show; the caller shows the
 * text. [onLoaded]: the picture is there. [shadow]: drawn under the picture, in its shape.
 */
@Composable
fun Logo(
    url: String,
    title: String,
    maxWidth: Int,
    maxHeight: Int,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
    shadow: Shadow? = null,
    onLoaded: () -> Unit = {},
) {
    var size by remember(url) { mutableStateOf(DpSize.Zero) }
    var image by remember(url) { mutableStateOf<Image?>(null) }
    val context = LocalPlatformContext.current
    val request =
        remember(context, url) {
            ImageRequest.Builder(context)
                .data(url)
                .size(CoilSize.ORIGINAL)
                .transformations(CropTransparentMargins)
                .build()
        }
    val fade = rememberLateFade(url)
    // Remembered: a new one at each composition would make the shadow again.
    val shadowed =
        remember(image, shadow) {
            if (shadow != null) Modifier.imageShadow(image, shadow) else Modifier
        }
    AsyncImage(
        request,
        title,
        modifier.size(size).then(fade.modifier).then(shadowed),
        onSuccess = {
            fade.arrived(it)
            val w = it.painter.intrinsicSize.width
            val h = it.painter.intrinsicSize.height
            if (!(w > 0f && h > 0f)) return@AsyncImage onFailed()
            val scale = minOf(1f, maxWidth / w, maxHeight / h)
            size = DpSize((w * scale).roundToInt().bp, (h * scale).roundToInt().bp)
            image = it.result.image
            onLoaded()
        },
        onError = { onFailed() },
        contentScale = ContentScale.Fit,
    )
}

/**
 * Show detail title: the logo in a box 100 px high and 720 px wide at most, bottom left, 32 px
 * above the metadata line; else the text, 72 px, or 56 px when it does not fit on one line (board
 * SdNoImg).
 */
@Composable
fun ShowTitle(title: String, logo: String?) {
    var failed by remember(logo) { mutableStateOf(false) }
    if (logo != null && !failed) {
        // 32 px to the metadata line, whose own 10 px top margin counts in them, as CSS margins
        // collapse.
        Box(
            Modifier.padding(bottom = 22.bp).height(100.bp),
            contentAlignment = Alignment.BottomStart,
        ) {
            Logo(logo, title, 720, 100, { failed = true })
        }
        return
    }
    val measurer = rememberTextMeasurer()
    val width = with(LocalDensity.current) { DETAIL_TEXT_WIDTH.bp.roundToPx() }
    val large = Type.DetailTitle
    val long = Type.DetailTitleLong
    val style =
        remember(title, measurer, width, large, long) {
            if (
                measurer
                    .measure(
                        title,
                        large,
                        maxLines = 1,
                        constraints = Constraints(maxWidth = width),
                    )
                    .hasVisualOverflow
            )
                long
            else large
        }
    TitleText(title, style)
}

/**
 * Film detail title: a fixed box of 760 × 326 px from 110 px from the top; the logo, 720 × 200 px
 * at most, centred top to bottom and aligned left; else the text, 72 px, at the same place.
 */
@Composable
fun FilmTitle(title: String, logo: String?) {
    var failed by remember(logo) { mutableStateOf(false) }
    Box(
        Modifier.width(DETAIL_TEXT_WIDTH.bp).height(FILM_TITLE_HEIGHT.bp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (logo != null && !failed) Logo(logo, title, 720, 200, { failed = true })
        else TitleText(title, Type.DetailTitle)
    }
}

/** Top and height of the film detail's title box, in board px. */
const val FILM_TITLE_TOP = 110
const val FILM_TITLE_HEIGHT = 326

/** Top of the show detail's header, whose first part is the title, in board px. */
const val SHOW_HEADER_TOP = 155

@Composable
private fun TitleText(title: String, style: TextStyle) {
    // No rule caps a long text title; three lines keep the header inside its place.
    BasicText(title, style = style, maxLines = 3, overflow = TextOverflow.Ellipsis)
}

/** Width of the detail screens' header texts. */
private const val DETAIL_TEXT_WIDTH = 760
