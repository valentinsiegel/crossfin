package dev.naison.crossfin.ui.design

import androidx.compose.runtime.Composable
import kotlin.js.ExperimentalWasmJsInterop

@Composable internal actual fun systemUses24Hour(): Boolean = true

internal actual fun localMillisOfDay(): Long = millisOfDay().toLong()

@OptIn(ExperimentalWasmJsInterop::class)
private fun millisOfDay(): Double = js("(d => d - new Date(d).setHours(0, 0, 0, 0))(Date.now())")
