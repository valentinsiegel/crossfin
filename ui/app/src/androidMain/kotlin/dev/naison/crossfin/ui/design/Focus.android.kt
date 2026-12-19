package dev.naison.crossfin.ui.design

import androidx.compose.ui.input.key.KeyEvent

internal actual fun KeyEvent.isRepeat(): Boolean = nativeKeyEvent.repeatCount > 0
