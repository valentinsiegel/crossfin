package dev.naison.crossfin.data.jellyfin

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.Repositories
import io.github.oshai.kotlinlogging.Appender
import io.github.oshai.kotlinlogging.DirectLoggerFactory
import io.github.oshai.kotlinlogging.KLoggingEvent
import io.github.oshai.kotlinlogging.KotlinLoggingConfiguration
import io.github.oshai.kotlinlogging.Level
import org.jellyfin.sdk.android.androidDevice
import org.jellyfin.sdk.createJellyfin
import org.jellyfin.sdk.model.ClientInfo

/**
 * The repositories of the Jellyfin server. Call once per process: DataStore allows a single
 * instance per file.
 */
fun jellyfinRepositories(
    context: Context,
    appVersion: String,
    coroutines: AppCoroutines,
): Repositories {
    useAndroidLog()
    val app = context.applicationContext
    // deviceInfo is left to the SDK default; it only serves the SDK's own address probing in
    // connect(). Every other call sends the device id saved in DataStore.
    val jellyfin = createJellyfin {
        this.context = app
        clientInfo = ClientInfo(name = "Crossfin", version = appVersion)
    }
    val store =
        PreferenceDataStoreFactory.create(
            // An unreadable file starts again empty: the user signs in again.
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        ) {
            app.preferencesDataStoreFile("jellyfin")
        }
    return JellyfinData(jellyfin, store, androidDevice(app).name, coroutines)
}

/**
 * The SDK logs through kotlin-logging, which on Android goes to SLF4J (absent here:
 * NoClassDefFoundError) or to logcat at INFO and above, where it would log every request URL. Send
 * only WARN and above to logcat.
 */
internal fun useAndroidLog() {
    KotlinLoggingConfiguration.loggerFactory = DirectLoggerFactory
    KotlinLoggingConfiguration.direct.logLevel = Level.WARN
    KotlinLoggingConfiguration.direct.appender =
        object : Appender {
            override fun log(loggingEvent: KLoggingEvent) {
                val priority = if (loggingEvent.level == Level.WARN) Log.WARN else Log.ERROR
                val cause = loggingEvent.cause?.let { "\n" + Log.getStackTraceString(it) }.orEmpty()
                Log.println(
                    priority,
                    loggingEvent.loggerName,
                    loggingEvent.message.orEmpty() + cause,
                )
            }
        }
}
