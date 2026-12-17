package dev.naison.crossfin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.app_name
import dev.naison.crossfin.ui.resources.quicksand
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.stringResource

/** Root of the common UI. Every target calls it from its entry point. */
@Composable
fun App() {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = stringResource(Res.string.app_name),
            style = TextStyle(
                color = Color.White,
                fontSize = 32.sp,
                fontFamily = FontFamily(Font(Res.font.quicksand, FontWeight.Bold)),
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}
