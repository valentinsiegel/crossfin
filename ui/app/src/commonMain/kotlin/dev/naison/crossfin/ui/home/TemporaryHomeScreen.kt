package dev.naison.crossfin.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import dev.naison.crossfin.ui.design.ContinueCardPlaceholder
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.TimeFormat
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.clockText

/**
 * TEMPORARY: stands for Home until the Home screen is built, and is replaced by it. Shows only the
 * Home loading state (board HoLoad).
 */
@Composable
fun TemporaryHomeScreen() {
    Box(Modifier.fillMaxSize()) {
        HeroBackground()
        TopBar(clockText(TimeFormat.System), tabsLoading = true, onSearch = {}, onSettings = {})
        Column(Modifier.offset(x = 96.bp, y = 204.bp)) {
            Placeholder(560.bp, 72.bp, Modifier.padding(top = 12.bp))
            Placeholder(360.bp, 18.bp, Modifier.padding(top = 34.bp))
            Placeholder(740.bp, 18.bp, Modifier.padding(top = 30.bp))
            Placeholder(600.bp, 18.bp, Modifier.padding(top = 22.bp))
            Row(Modifier.padding(top = 38.bp), horizontalArrangement = Arrangement.spacedBy(16.bp)) {
                Placeholder(170.bp, 68.bp)
                Placeholder(150.bp, 68.bp)
            }
        }
        Column(Modifier.offset(x = 92.bp, y = 700.bp), verticalArrangement = Arrangement.spacedBy(16.bp)) {
            Placeholder(280.bp, 26.bp, Modifier.padding(start = 4.bp, top = 8.bp, bottom = 9.bp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) { repeat(5) { ContinueCardPlaceholder() } }
        }
    }
}

/** Board HoLoad: the empty hero picture at the top right, faded to black at its left and bottom. */
@Composable
private fun BoxScope.HeroBackground() {
    Box(Modifier.align(Alignment.TopEnd).size(1280.bp, 720.bp).background(HERO)) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.horizontalGradient(0f to Color.Black, 0.25f to Color(0xD9000000), 0.65f to Color.Transparent),
            ),
        )
        Box(
            Modifier.align(Alignment.BottomCenter).size(1280.bp, 260.bp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black))),
        )
    }
}

private val HERO = Color(0xFF141414)
