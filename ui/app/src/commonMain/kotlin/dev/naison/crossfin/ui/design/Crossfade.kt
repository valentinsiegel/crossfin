package dev.naison.crossfin.ui.design

import androidx.compose.animation.core.animate
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * How old and new content cross, in ms: the old fades out in [outMillis]; the new starts [inDelay]
 * later, fades in and grows from [inScale] in [inMillis]. Texts have no background of their own:
 * the boards' new picture fading in over the old one is drawn as the old fading out while the new
 * fades in.
 */
class Crossing(val outMillis: Int, val inMillis: Int, val inDelay: Int = 0, val inScale: Float = 1f)

/** Tab, season, Settings category (AnTabMin, AnTabNorm); null at None. */
fun Motion.tabCrossing(): Crossing? = when (this) {
    Motion.None -> null
    Motion.Minimal -> Crossing(AnTab.MINIMAL, AnTab.MINIMAL)
    Motion.Normal -> Crossing(AnTab.NORMAL_OUT, AnTab.NORMAL_IN, AnTab.NORMAL_IN_DELAY, AnTab.NORMAL_IN_SCALE)
}

/** At Normal a crossfade of [millis] (AnHeadNorm, AnMarkNorm, AnConnectNorm, AnFindNorm); at once otherwise. */
fun Motion.normalCrossing(millis: Int): Crossing? = if (this == Motion.Normal) Crossing(millis, millis) else null

/**
 * [content] for [value]. When the [key] of [value] changes, the content of the old value and of the
 * new one cross as [crossing] says (null: the new one replaces the old at once). Two contents at
 * most: a change during another drops the oldest, and the one coming in fades out from where it is.
 * The content going away keeps the value it had and cannot take the focus.
 */
@Composable
fun <T> Crossfade(value: T, key: (T) -> Any?, crossing: Crossing?, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val scope = rememberCoroutineScope()
    val shown = remember(scope) { Shown(value, key(value), scope) }
    shown.show(value, key(value), crossing)
    Box(modifier) {
        shown.entries.forEach { entry ->
            key(entry.key) {
                val layer = if (crossing != null) {
                    Modifier.graphicsLayer {
                        alpha = entry.alpha
                        scaleX = entry.scale
                        scaleY = entry.scale
                    }
                } else {
                    Modifier
                }
                val closed = if (entry.leaving) Modifier.focusProperties { onEnter = { cancelFocusChange() } }.focusGroup() else Modifier
                Box(layer.then(closed)) { CompositionLocalProvider(LocalLeaving provides entry.leaving) { content(entry.value) } }
            }
        }
    }
}

/** Whether the content of a [Crossfade] being composed is going away. */
val LocalLeaving = compositionLocalOf { false }

@Stable
private class Entry<T>(val key: Any?, value: T) {
    var value by mutableStateOf(value)
    var alpha by mutableFloatStateOf(1f)
    var scale by mutableFloatStateOf(1f)
    var leaving by mutableStateOf(false)
    var job: Job? = null
}

@Stable
private class Shown<T>(value: T, key: Any?, private val scope: CoroutineScope) {
    val entries = mutableStateListOf(Entry(key, value))

    fun show(value: T, key: Any?, crossing: Crossing?) {
        val current = entries.last()
        if (current.key == key) {
            current.value = value
            return
        }
        if (crossing == null) {
            entries.forEach { it.job?.cancel() }
            entries.clear()
            entries += Entry(key, value)
            return
        }
        // Coming back to a content that is going away: it comes in again from where it is.
        val incoming = entries.firstOrNull { it.key == key }?.also { entries.remove(it) } ?: Entry(key, value).apply {
            alpha = 0f
            scale = crossing.inScale
        }
        incoming.value = value
        incoming.leaving = false
        while (entries.size > 1) entries.removeAt(0).job?.cancel()
        entries.forEach { out ->
            out.leaving = true
            out.job?.cancel()
            out.job = scope.launch {
                animate(out.alpha, 0f, animationSpec = ease(crossing.outMillis)) { v, _ -> out.alpha = v }
                entries.remove(out)
            }
        }
        entries += incoming
        incoming.job?.cancel()
        val from = incoming.alpha
        val fromScale = incoming.scale
        incoming.job = scope.launch {
            animate(0f, 1f, animationSpec = ease(crossing.inMillis, crossing.inDelay)) { v, _ ->
                incoming.alpha = from + (1f - from) * v
                incoming.scale = fromScale + (1f - fromScale) * v
            }
        }
    }
}
