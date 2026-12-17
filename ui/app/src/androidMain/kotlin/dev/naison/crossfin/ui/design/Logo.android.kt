package dev.naison.crossfin.ui.design

import android.graphics.Bitmap
import coil3.size.Size
import coil3.transform.Transformation

internal actual val CropTransparentMargins: Transformation = object : Transformation() {
    override val cacheKey = "cropTransparentMargins"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        // getPixels does not work on a hardware bitmap.
        val bitmap = if (input.config == Bitmap.Config.HARDWARE) input.copy(Bitmap.Config.ARGB_8888, false) else input
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        var left = w
        var top = h
        var right = -1
        var bottom = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (pixels[y * w + x] ushr 24 == 0) continue
                if (x < left) left = x
                if (x > right) right = x
                if (y < top) top = y
                bottom = y
            }
        }
        if (right < 0 || (left == 0 && top == 0 && right == w - 1 && bottom == h - 1)) return bitmap
        return Bitmap.createBitmap(bitmap, left, top, right - left + 1, bottom - top + 1)
    }
}
