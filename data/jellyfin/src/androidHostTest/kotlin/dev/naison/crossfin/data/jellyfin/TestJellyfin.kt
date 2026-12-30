package dev.naison.crossfin.data.jellyfin

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.Secret
import io.ktor.client.engine.okhttp.OkHttp
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking

/**
 * A [JellyfinData] that keeps its settings in [store]: by default a new file each time, as
 * DataStore allows one instance per file in a process. The real dispatchers and the app's HTTP
 * engine: these tests talk to a server on a socket. The search of the local network finds nothing.
 */
internal fun testData(
    store: DataStore<Preferences> = PreferenceDataStoreFactory.create {
        Files.createTempDirectory("store").resolve("test.preferences_pb").toFile()
    },
): JellyfinData =
    JellyfinData(
        OkHttp.create(),
        { emptyFlow() },
        store,
        "test",
        "Crossfin host test",
        AppCoroutines(CoroutineScope(Dispatchers.Default), Dispatchers.IO, Dispatchers.Default),
    )

/** The calls to the server at [address], with no user. */
internal fun testApi(address: String): Api = runBlocking { testData().connection.api(address) }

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

/**
 * A server on localhost that keeps each request and answers what [answer] gives for it: a status
 * and a JSON body, with the headers of [headers].
 */
internal class FakeServer(
    headers: (Request) -> Map<String, String> = { mapOf("Content-Type" to "application/json") },
    answer: (Request) -> Pair<Int, String> = { 200 to "{}" },
) {
    /** [query] as it was sent, not decoded. [headers]: by name in lower case. */
    class Request(
        val method: String,
        val path: String,
        val query: String,
        val headers: Map<String, String>,
        val body: String,
    )

    val requests = CopyOnWriteArrayList<Request>()

    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = Executors.newCachedThreadPool()
            createContext("/") { exchange ->
                val request =
                    Request(
                        exchange.requestMethod,
                        exchange.requestURI.rawPath,
                        exchange.requestURI.rawQuery.orEmpty(),
                        exchange.requestHeaders.entries.associate {
                            it.key.lowercase() to it.value.joinToString(",")
                        },
                        exchange.requestBody.readBytes().decodeToString(),
                    )
                requests += request
                val (status, body) = answer(request)
                val bytes = body.toByteArray()
                headers(request).forEach { (name, value) ->
                    exchange.responseHeaders.add(name, value)
                }
                // -1: no body.
                exchange.sendResponseHeaders(
                    status,
                    if (bytes.isEmpty()) -1 else bytes.size.toLong(),
                )
                exchange.responseBody.use { it.write(bytes) }
            }
            start()
        }

    val address = "http://127.0.0.1:${server.address.port}"

    fun stop() = server.stop(0)
}
