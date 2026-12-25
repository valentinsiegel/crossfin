package dev.naison.crossfin.data.jellyfin

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.runBlocking

/**
 * [JellyfinDetails.film] against a fake server on localhost whose single item has an old position
 * (issue #67).
 */
class FilmPositionTest {
    init {
        useAndroidLog()
    }

    private val filmId = "00000000000000000000000000000002"
    private var listStatus = 200
    private var listed = true

    private fun film(minutes: Int) =
        """{"Id":"$filmId","Type":"Movie","Name":"F","UserData":{"PlaybackPositionTicks":${minutes * 600_000_000L},"PlayCount":1,"IsFavorite":false,"Played":false,"Key":"k","ItemId":"$filmId"}}"""

    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = Executors.newCachedThreadPool()
            createContext("/") { exchange ->
                val (status, body) =
                    when {
                        exchange.requestURI.path.startsWith("/Items/") -> 200 to film(minutes = 123)
                        else ->
                            listStatus to
                                """{"Items":[${if (listed) film(minutes = 128) else ""}],"TotalRecordCount":1,"StartIndex":0}"""
                    }
                val bytes = body.toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(status, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            start()
        }

    // A new file per test: DataStore allows one instance per file in a process.
    private val data =
        JellyfinData(
                testJellyfin(),
                PreferenceDataStoreFactory.create {
                    Files.createTempDirectory("store").resolve("test.preferences_pb").toFile()
                },
                "Crossfin host test",
            )
            .also {
                val address = "http://127.0.0.1:${server.address.port}"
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

    @AfterTest
    fun stop() {
        runBlocking { data.connection.signOut() }
        server.stop(0)
    }

    private fun position() = runBlocking {
        data.details.film(filmId)
    }
        .let {
            assertTrue(it is Outcome.Success, "$it")
            it.value.watch.position
        }

    @Test fun thePositionComesFromTheList() = assertEquals(128.minutes, position())

    @Test
    fun aFilmNotListedKeepsItsOwnPosition() {
        listed = false
        assertEquals(123.minutes, position())
    }

    /** The detail asks again after a failure; an old position would stay. */
    @Test
    fun aFailedListFailsTheFilm() {
        listStatus = 500
        assertEquals(
            Outcome.Failure(DataError.Unexpected),
            runBlocking { data.details.film(filmId) },
        )
    }
}
