package dev.naison.crossfin.data.jellyfin

import android.content.ContextWrapper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import org.jellyfin.sdk.createJellyfin
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.DeviceInfo

/**
 * A Jellyfin instance for host tests: the SDK only needs a non-null Context when deviceInfo is
 * given.
 */
internal fun testJellyfin() = createJellyfin {
    context = object : ContextWrapper(null) {}
    clientInfo = ClientInfo(name = "Crossfin", version = "test")
    deviceInfo = DeviceInfo(id = "crossfin-host-test", name = "Crossfin host test")
}

/**
 * Kept under build/ so the device id, and so the server's device entry, stays the same across runs.
 */
internal fun testJellyfinData(name: String): JellyfinData {
    val file = File("build/test-datastore/$name.preferences_pb")
    val store = PreferenceDataStoreFactory.create { file }
    return JellyfinData(testJellyfin(), store, "Crossfin host test")
}
