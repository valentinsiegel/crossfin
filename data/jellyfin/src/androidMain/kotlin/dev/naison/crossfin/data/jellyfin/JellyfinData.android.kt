package dev.naison.crossfin.data.jellyfin

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import org.jellyfin.sdk.android.androidDevice
import org.jellyfin.sdk.createJellyfin
import org.jellyfin.sdk.model.ClientInfo

/** Call once per process: DataStore allows a single instance per file. */
fun JellyfinData(context: Context, appVersion: String): JellyfinData {
    useAndroidLog()
    val app = context.applicationContext
    // deviceInfo is left to the SDK default; it only serves the SDK's own address probing in connect().
    // Every other call sends the device id saved in DataStore.
    val jellyfin = createJellyfin {
        this.context = app
        clientInfo = ClientInfo(name = "Crossfin", version = appVersion)
    }
    val store = PreferenceDataStoreFactory.create { app.preferencesDataStoreFile("jellyfin") }
    return JellyfinData(jellyfin, store, androidDevice(app).name)
}

/**
 * The SDK logs through kotlin-logging, which on Android uses SLF4J unless this property is set before its first
 * logger is created. SLF4J is not on the classpath, so without it the first SDK log throws NoClassDefFoundError.
 */
internal fun useAndroidLog() {
    System.setProperty("kotlin-logging-to-android-native", "true")
}
