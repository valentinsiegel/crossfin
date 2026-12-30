package dev.naison.crossfin.ui.design

import androidx.compose.runtime.Composable

/** iOS has no setting that turns every animation off. */
@Composable internal actual fun systemAnimationsOff(): Boolean = false
