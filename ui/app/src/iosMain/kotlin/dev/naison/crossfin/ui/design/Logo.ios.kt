package dev.naison.crossfin.ui.design

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.graphics.toArgb
import coil3.Bitmap
import coil3.Image
import coil3.size.Size
import coil3.toBitmap
import coil3.transform.Transformation
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect

internal actual val CropTransparentMargins: Transformation =
    object : Transformation() {
        override val cacheKey = "cropTransparentMargins"

        override suspend fun transform(input: Bitmap, size: Size): Bitmap {
            val w = input.width
            val h = input.height
            // One byte per pixel: its alpha.
            val alphas =
                checkNotNull(
                    input.readPixels(
                        ImageInfo(w, h, ColorType.ALPHA_8, ColorAlphaType.PREMUL),
                        w,
                    ),
                )
            var left = w
            var top = h
            var right = -1
            var bottom = -1
            for (y in 0 until h) {
                for (x in 0 until w) {
                    if (alphas[y * w + x].toUByte().toInt() <= EMPTY_ALPHA) continue
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    bottom = y
                }
            }
            check(right >= 0) { "Nothing visible in the logo" }
            if (left == 0 && top == 0 && right == w - 1 && bottom == h - 1) return input
            val cropped = Bitmap()
            check(input.extractSubset(cropped, IRect.makeLTRB(left, top, right + 1, bottom + 1)))
            return cropped
        }
    }

/** Alpha up to which a pixel counts as empty: 3 %. */
private const val EMPTY_ALPHA = 8

// Skia draws the shadow alone, in the image's shape. The blur is the one of the texts' shadows
// (Compose gives Skia this sigma for a blur radius).
internal actual fun Modifier.imageShadow(image: Image?, shadow: Shadow): Modifier = drawWithCache {
    if (image == null || size.isEmpty()) return@drawWithCache onDrawBehind {}
    val source = SkiaImage.makeFromBitmap(image.toBitmap())
    val sigma = if (shadow.blurRadius > 0f) shadow.blurRadius * 0.57735f + 0.5f else 0f
    val paint =
        Paint().apply {
            imageFilter =
                ImageFilter.makeDropShadowOnly(
                    shadow.offset.x,
                    shadow.offset.y,
                    sigma,
                    sigma,
                    shadow.color.toArgb(),
                )
        }
    val area = Rect.makeWH(size.width, size.height)
    onDrawBehind { drawIntoCanvas { it.skiaCanvas.drawImageRect(source, area, paint) } }
}
