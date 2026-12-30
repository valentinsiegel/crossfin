package dev.naison.crossfin.core

import kotlin.experimental.ExperimentalNativeApi
import platform.Foundation.NSLog

// Only a debug build of the framework writes. The text is the format itself: NSLog reads a Kotlin
// string given as an argument of the format as an address, and the app stops.
@OptIn(ExperimentalNativeApi::class)
actual fun log(message: String, cause: Throwable?) {
    if (Platform.isDebugBinary)
        NSLog((if (cause == null) message else "$message: $cause").replace("%", "%%"))
}
