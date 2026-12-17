package dev.naison.crossfin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.naison.crossfin.ui.design.Colors

/**
 * TEMPORARY: an empty black screen that stands for every screen not built yet (library, Search,
 * show and film detail, player). Back leaves it. Each one replaces its route in App.
 */
@Composable
fun TemporaryScreen() {
    Box(Modifier.fillMaxSize().background(Colors.Background))
}
