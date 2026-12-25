package dev.naison.crossfin.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

/**
 * The element of a screen that had the focus last, kept while the screen is in the back stack, so
 * that coming back with Back puts the focus there again (board NavBack).
 */
@Stable
class FocusMemory internal constructor(private val saved: MutableState<String>) {
    private val requesters = HashMap<String, FocusRequester>()

    /** The modifier of each key, built once: see [focusMemory]. */
    internal val modifiers = HashMap<String, Modifier>()

    val key: String
        get() = saved.value

    fun requester(key: String): FocusRequester = requesters.getOrPut(key) { FocusRequester() }

    /**
     * Puts the focus on the element of [key], after the next frame so that lazy lists have laid out
     * their items. False when that element is not on screen.
     */
    suspend fun focus(key: String = this.key): Boolean {
        withFrameNanos {}
        return requester(key).requestFocus(FocusDirection.Enter)
    }

    /** Makes [key] the element to focus next, without moving the focus now. */
    fun select(key: String) {
        saved.value = key
    }
}

/**
 * A screen's [FocusMemory]. Nothing is remembered at first (key ""): each screen then puts the
 * focus on its opening element. [initial]: an element to start from, for tests.
 */
@Composable
fun rememberFocusMemory(initial: String = ""): FocusMemory {
    val saved = rememberSaveable { mutableStateOf(initial) }
    return remember(saved) { FocusMemory(saved) }
}

/**
 * Calls [gone] when the element that had the focus was one of [keys] and is not any more: what it
 * showed was removed on the server. [keys] null: loading.
 */
@Composable
fun FocusGone(focus: FocusMemory, keys: Set<String>?, gone: suspend (key: String) -> Unit) {
    // Read before the TV gives the focus to another element.
    val key = remember(keys) { focus.key }
    val before = remember { arrayOf(emptySet<String>()) }
    LaunchedEffect(keys) {
        if (keys == null) return@LaunchedEffect
        val removed = key in before[0] && key !in keys
        before[0] = keys
        if (removed) gone(key)
    }
}

/**
 * Marks this element as [key] in [memory]: the memory is updated when it, or a child, takes the
 * focus. The modifier of a key is the same object at each call: an element that gets it again is
 * not composed again for it.
 */
fun Modifier.focusMemory(memory: FocusMemory, key: String): Modifier =
    this then
        memory.modifiers.getOrPut(key) {
            Modifier.focusRequester(memory.requester(key)).onFocusChanged {
                if (it.hasFocus) memory.select(key)
            }
        }
