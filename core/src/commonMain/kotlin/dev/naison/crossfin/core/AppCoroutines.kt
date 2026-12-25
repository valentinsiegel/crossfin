package dev.naison.crossfin.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

/**
 * Where the app's coroutines run. The app creates one and the dependency graphs give it to the
 * classes that need it; a test gives its own. [scope] lives as long as the app and runs on the main
 * thread: for work that goes on after the screen that started it. [io]: for calls that block a
 * thread. [default]: for long computations.
 */
class AppCoroutines(
    val scope: CoroutineScope,
    val io: CoroutineDispatcher,
    val default: CoroutineDispatcher,
)
