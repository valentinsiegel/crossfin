package dev.naison.crossfin.ui.design

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun systemAnimationsOff(): Boolean =
    tvSetting(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)) {
        Settings.Global.getFloat(
            it.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }

/** What [read] gives for the TV's setting at [uri], read again when the setting changes. */
@Composable
internal fun <T> tvSetting(uri: Uri, read: (Context) -> T): T {
    val context = LocalContext.current
    var value by remember(context) { mutableStateOf(read(context)) }
    DisposableEffect(context) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    value = read(context)
                }
            }
        context.contentResolver.registerContentObserver(uri, false, observer)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    return value
}
