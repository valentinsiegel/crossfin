package dev.naison.crossfin.ui.player

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.Trickplay
import dev.naison.crossfin.core.picture
import dev.naison.crossfin.ui.TEST_TIMEOUT
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The preview picture is cut by proportion, whatever size the sheet was decoded at. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TrickplayCropTest {
    private val colours = listOf(Color.Red, Color.Green, Color.Blue, Color.Yellow)

    /** A 2 × 2 sheet of 480 × 270 server pictures, decoded at [scale] of its size. */
    private fun sheet(scale: Float): ImageBitmap {
        val width = (960 * scale).toInt()
        val height = (540 * scale).toInt()
        val bitmap = ImageBitmap(width, height)
        val canvas = Canvas(bitmap)
        colours.forEachIndexed { i, colour ->
            val left = (i % 2) * width / 2f
            val top = (i / 2) * height / 2f
            canvas.drawRect(
                left,
                top,
                left + width / 2f,
                top + height / 2f,
                Paint().apply { color = colour },
            )
        }
        return bitmap
    }

    private fun draw(sheet: ImageBitmap, index: Int): Color {
        val trickplay = Trickplay(480, 270, 2, 2, 4, 10.seconds, listOf("sheet"), Secret("a"))
        val target = ImageBitmap(104, 58)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(target), Size(104f, 58f)) {
            drawTrickplayPicture(BitmapPainter(sheet), trickplay, trickplay.picture(index))
        }
        val pixels = target.toPixelMap()
        // Inside the picture, away from the edges where filtering mixes the neighbours.
        return pixels[52, 29].also { assertEquals(it, pixels[10, 10]) }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun eachPictureAtFullSizeAndScaledDown() {
        for (scale in listOf(1f, 0.4f)) {
            colours.forEachIndexed { index, colour ->
                assertEquals("picture $index at $scale", colour, draw(sheet(scale), index))
            }
        }
    }
}
