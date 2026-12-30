package dev.naison.crossfin.data.jellyfin

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.Repositories
import io.ktor.client.engine.darwin.Darwin
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.emptyFlow
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIDevice

/**
 * The repositories of the Jellyfin server. Call once per process: DataStore allows a single
 * instance per file. No server is looked for on the local network: sending to every device of the
 * network needs an entitlement Apple grants on request.
 */
fun jellyfinRepositories(appVersion: String, coroutines: AppCoroutines): Repositories {
    val store =
        PreferenceDataStoreFactory.createWithPath(
            // An unreadable file starts again empty: the user signs in again.
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        ) {
            storeDirectory() / "jellyfin.preferences_pb"
        }
    return JellyfinData(
        Darwin.create(),
        ServerSearch { emptyFlow() },
        store,
        appVersion,
        // "iPhone" or "iPad": iOS gives the name the user chose only with an entitlement.
        UIDevice.currentDevice.name,
        coroutines,
    )
}

/**
 * Where DataStore keeps its file. Nothing of it is backed up or moved to another device: the saved
 * sign in holds an access token.
 */
@OptIn(ExperimentalForeignApi::class)
private fun storeDirectory(): Path {
    val files = NSFileManager.defaultManager
    val directory =
        checkNotNull(
            files
                .URLForDirectory(
                    NSApplicationSupportDirectory,
                    NSUserDomainMask,
                    appropriateForURL = null,
                    create = true,
                    error = null,
                )
                ?.URLByAppendingPathComponent("datastore"),
        )
    files.createDirectoryAtURL(
        directory,
        withIntermediateDirectories = true,
        attributes = null,
        error = null,
    )
    directory.setResourceValue(true, NSURLIsExcludedFromBackupKey, error = null)
    return checkNotNull(directory.path).toPath()
}
