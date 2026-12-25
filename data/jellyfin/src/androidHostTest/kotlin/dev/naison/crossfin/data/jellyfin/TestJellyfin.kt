package dev.naison.crossfin.data.jellyfin

import android.content.ContextWrapper
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.Secret
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
 * A [JellyfinData] that keeps its settings in [store]: by default a new file each time, as
 * DataStore allows one instance per file in a process. The real dispatchers: these tests talk to a
 * server on a socket.
 */
internal fun testData(
    store: DataStore<Preferences> = PreferenceDataStoreFactory.create {
        Files.createTempDirectory("store").resolve("test.preferences_pb").toFile()
    },
): JellyfinData =
    JellyfinData(
        testJellyfin(),
        store,
        "Crossfin host test",
        AppCoroutines(CoroutineScope(Dispatchers.Default), Dispatchers.IO, Dispatchers.Default),
    )

/** A [JellyfinData] signed in to the fake server at [address]. */
internal fun signedInData(address: String): JellyfinData =
    testData().also {
        runBlocking {
            it.connection.signIn(
                StoredAccount(
                    "s",
                    "Server",
                    address,
                    "00000000000000000000000000000001",
                    "One",
                    Secret("t"),
                ),
            )
        }
    }
