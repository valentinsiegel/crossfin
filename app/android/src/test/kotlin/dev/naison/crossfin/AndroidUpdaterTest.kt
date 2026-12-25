package dev.naison.crossfin

import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.AppRelease
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import java.net.InetSocketAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AndroidUpdaterTest {
    private val context = RuntimeEnvironment.getApplication()
    private val coroutines =
        AppCoroutines(CoroutineScope(Dispatchers.Default), Dispatchers.IO, Dispatchers.Default)
    private val updater = AndroidUpdater(context, coroutines)

    @Test
    fun anApkAtAnHttpAddressIsNotDownloaded() {
        val apk = byteArrayOf(1, 2, 3)
        var requests = 0
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            requests++
            exchange.sendResponseHeaders(200, apk.size.toLong())
            exchange.responseBody.use { it.write(apk) }
        }
        server.start()
        try {
            val release =
                AppRelease(
                    versionCode = 2,
                    versionName = "0.2.2",
                    notes = emptyList(),
                    apk = "http://127.0.0.1:${server.address.port}/crossfin-0.2.2.apk",
                    size = apk.size.toLong(),
                )
            val outcome = runBlocking { updater.download(release) {} }
            assertEquals(Outcome.Failure(DataError.Unreachable), outcome)
            assertEquals(0, requests)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun theChoicesAreKeptForTheNextStart() {
        assertTrue(updater.automatic, "automatic until changed")
        assertEquals(0, updater.announced)
        assertEquals(null, updater.installing)
        updater.changeAutomatic(false)
        updater.markAnnounced(58)
        updater.markInstalling(58)
        val again = AndroidUpdater(context, coroutines)
        assertEquals(false, again.automatic)
        assertEquals(58, again.announced)
        assertEquals(58, again.installing)
    }
}
