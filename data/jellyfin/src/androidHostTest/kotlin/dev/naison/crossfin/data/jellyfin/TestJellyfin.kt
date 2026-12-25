package dev.naison.crossfin.data.jellyfin

import android.content.ContextWrapper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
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
 * A [JellyfinData] signed in to the fake server at [address]. On a new file each time: DataStore
 * allows one instance per file in a process.
 */
internal fun signedInData(address: String): JellyfinData =
    JellyfinData(
            testJellyfin(),
            PreferenceDataStoreFactory.create {
                Files.createTempDirectory("store").resolve("test.preferences_pb").toFile()
            },
            "Crossfin host test",
        )
        .also {
            runBlocking {
                it.connection.signIn(
                    StoredAccount(
                        "s",
                        "Server",
                        address,
                        "00000000000000000000000000000001",
                        "One",
                        "t",
                    ),
                )
            }
        }
