package dev.naison.crossfin.data.jellyfin

import android.content.Context
import android.os.Build
import android.provider.Settings
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.Repositories
import io.ktor.client.engine.okhttp.OkHttp

/**
 * The repositories of the Jellyfin server. Call once per process: DataStore allows a single
 * instance per file.
 */
fun jellyfinRepositories(
    context: Context,
    appVersion: String,
    coroutines: AppCoroutines,
): Repositories {
    val app = context.applicationContext
    val store =
        PreferenceDataStoreFactory.create(
            // An unreadable file starts again empty: the user signs in again.
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        ) {
            app.preferencesDataStoreFile("jellyfin")
        }
    return JellyfinData(
        OkHttp.create(),
        UdpServerSearch(coroutines.io),
        store,
        appVersion,
        deviceName(app),
        coroutines,
    )
}

/**
 * The name the server shows for this device: the one of the device's settings, else its maker and
 * model. As the Jellyfin SDK the app used before (androidDevice, 1.9.4).
 */
private fun deviceName(context: Context): String {
    val name = Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
    if (!name.isNullOrBlank()) return name
    val maker = Build.MANUFACTURER
    val model = Build.MODEL
    return if (model.startsWith(maker) || maker.isBlank()) model else "$maker $model"
}
