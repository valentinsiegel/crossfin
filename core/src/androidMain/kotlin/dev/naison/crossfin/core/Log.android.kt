package dev.naison.crossfin.core

import android.util.Log

// Log.d: the R8 rules of the app (proguard-rules.pro) remove these calls from the release build.
actual fun log(message: String, cause: Throwable?) {
    Log.d("Crossfin", message, cause)
}
