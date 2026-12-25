package dev.naison.crossfin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.naison.crossfin.ui.design.captureBoard
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.noto_sans
import dev.naison.crossfin.ui.resources.quicksand
import org.jetbrains.compose.resources.Font
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class AppScreenshotTest {
    @Test(timeout = TEST_TIMEOUT)
    fun fonts() = captureBoard {
        Column(Modifier.fillMaxSize().background(Color.Black).padding(40.dp)) {
            listOf(FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).forEach { weight ->
                Sample(
                    "Quicksand ${weight.weight} — Éléments déjà vus à côté",
                    FontFamily(Font(Res.font.quicksand, weight)),
                    weight,
                )
            }
            listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold).forEach { weight ->
                Sample(
                    "Noto Sans ${weight.weight} — Éléments déjà vus à côté",
                    FontFamily(Font(Res.font.noto_sans, weight)),
                    weight,
                )
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun Sample(text: String, family: FontFamily, weight: FontWeight) {
    BasicText(
        text,
        style =
            TextStyle(
                color = Color.White,
                fontSize = 32.sp,
                fontFamily = family,
                fontWeight = weight,
            ),
    )
}
