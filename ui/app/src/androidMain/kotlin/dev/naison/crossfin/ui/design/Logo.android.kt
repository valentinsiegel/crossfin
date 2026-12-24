package dev.naison.crossfin.ui.design

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.scale
import coil3.Image
import coil3.size.Size
import coil3.toBitmap
import coil3.transform.Transformation
import kotlin.math.roundToInt

// Requests with transformations get software bitmaps (coil 3.7.0, RequestService.android.kt,
// isBitmapConfigValidMainThread), so getPixels works on the input.
internal actual val CropTransparentMargins: Transformation =
    object : Transformation() {
        override val cacheKey = "cropTransparentMargins"

        override suspend fun transform(input: Bitmap, size: Size): Bitmap {
            val w = input.width
            val h = input.height
            val pixels = IntArray(w * h)
            input.getPixels(pixels, 0, w, 0, 0, w, h)
            var left = w
            var top = h
            var right = -1
            var bottom = -1
            for (y in 0 until h) {
                for (x in 0 until w) {
                    if (pixels[y * w + x] ushr 24 <= EMPTY_ALPHA) continue
                    if (x < left) left = x
                    if (x > right) right = x
                    if (y < top) top = y
                    bottom = y
                }
            }
            check(right >= 0) { "Nothing visible in the logo" }
            if (left == 0 && top == 0 && right == w - 1 && bottom == h - 1) return input
            return Bitmap.createBitmap(input, left, top, right - left + 1, bottom - top + 1)
        }
    }

/** Alpha up to which a pixel counts as empty: 3 %. */
private const val EMPTY_ALPHA = 8

// The blur is made once per size on a software copy of the picture's alpha: Modifier.blur and
// RenderEffect need Android 12. BlurMaskFilter takes the radius as Paint.setShadowLayer does for
// the texts' shadows.
internal actual fun Modifier.imageShadow(image: Image?, shadow: Shadow): Modifier = drawWithCache {
    val width = size.width.roundToInt()
    val height = size.height.roundToInt()
    if (image == null || width <= 0 || height <= 0) return@drawWithCache onDrawBehind {}
    val offset = IntArray(2)
    val blur =
        Paint().apply {
            if (shadow.blurRadius > 0f)
                maskFilter = BlurMaskFilter(shadow.blurRadius, BlurMaskFilter.Blur.NORMAL)
        }
    val mask = image.toBitmap().scale(width, height).extractAlpha(blur, offset)
    val paint = Paint().apply { color = shadow.color.toArgb() }
    onDrawBehind {
        drawIntoCanvas {
            it.nativeCanvas.drawBitmap(
                mask,
                offset[0] + shadow.offset.x,
                offset[1] + shadow.offset.y,
                paint,
            )
        }
    }
}
