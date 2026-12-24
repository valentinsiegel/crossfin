package dev.naison.crossfin.ui.show

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.test.core.app.ActivityScenario
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.Uri
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import java.time.Duration
import org.robolectric.Shadows.shadowOf

/**
 * URL of the test logo: a white block of [LOGO_WIDTH] × [LOGO_HEIGHT] px in transparent margins.
 */
const val LOGO = "logo"
const val LOGO_WIDTH = 400
const val LOGO_HEIGHT = 100

/**
 * Runs [content] with Coil's real pipeline, transformations included, in place of the screenshots'
 * preview pictures: [LOGO] gives the logo picture, any other URL a flat colour.
 */
@OptIn(DelicateCoilApi::class)
@Composable
fun WithRealPictures(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalInspectionMode provides false, content = content)
}

@OptIn(DelicateCoilApi::class)
fun useTestPictures() = SingletonImageLoader.setUnsafe { context ->
    ImageLoader.Builder(context)
        .components {
            add(
                Fetcher.Factory<Uri> { data, _, _ ->
                    Fetcher {
                        ImageFetchResult(
                            picture(data.toString()).asImage(),
                            false,
                            DataSource.MEMORY,
                        )
                    }
                },
            )
        }
        .build()
}

@OptIn(DelicateCoilApi::class) fun resetPictures() = SingletonImageLoader.reset()

/** Lets Coil load on its own threads and the screen show the result. */
fun waitForPictures(scenario: ActivityScenario<ComponentActivity>) {
    repeat(10) {
        Thread.sleep(50)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
    }
    scenario.onActivity {}
}

/** Colour of the screen at ([x], [y]) in board px (1 board px is 1 screen px at 1080p). */
fun pixel(scenario: ActivityScenario<ComponentActivity>, x: Int, y: Int): Int {
    var color = 0
    scenario.onActivity {
        val view = it.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        color = bitmap.getPixel(x, y)
    }
    return color
}

private fun picture(url: String): Bitmap {
    if (url != LOGO)
        return Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
            eraseColor(0xFF34404C.toInt())
        }
    val logo = Bitmap.createBitmap(LOGO_WIDTH + 200, LOGO_HEIGHT + 200, Bitmap.Config.ARGB_8888)
    // A near-transparent pixel in the margin, as anti-aliasing leaves: it is not part of the logo.
    logo.setPixel(5, 5, Color.argb(4, 255, 255, 255))
    Canvas(logo)
        .drawRect(
            100f,
            100f,
            100f + LOGO_WIDTH,
            100f + LOGO_HEIGHT,
            Paint().apply { color = Color.WHITE },
        )
    return logo
}
