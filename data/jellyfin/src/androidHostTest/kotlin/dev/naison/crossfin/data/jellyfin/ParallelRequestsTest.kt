package dev.naison.crossfin.data.jellyfin

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.Outcome
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * Independent requests of a screen are in flight together, and a failing secondary one leaves its
 * part empty. The fake server holds every request until [expected] requests have arrived; a request
 * still alone after 3 s gets HTTP 500, so a chained call fails the test.
 */
class ParallelRequestsTest {
    init {
        useAndroidLog()
    }

    private val id = "00000000000000000000000000000002"
    private var expected = CountDownLatch(1)

    /** Status for a request, from its path and query; 200 by default. */
    private var status: (path: String, query: String) -> Int = { _, _ -> 200 }

    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = Executors.newCachedThreadPool()
            createContext("/") { exchange ->
                val path = exchange.requestURI.path
                val query = exchange.requestURI.rawQuery.orEmpty()
                val latch = expected
                latch.countDown()
                val together = latch.await(3, TimeUnit.SECONDS)
                val body =
                    when {
                        path.startsWith("/Items/") -> """{"Id":"$id","Type":"Series","Name":"N"}"""
                        else -> """{"Items":[],"TotalRecordCount":0,"StartIndex":0}"""
                    }.toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(
                    if (together) status(path, query) else 500,
                    body.size.toLong(),
                )
                exchange.responseBody.use { it.write(body) }
            }
            start()
        }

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

    // Show item, seasons and last played episode. The start episode's other requests come after:
    // they are alone, so [status] of the tests below must not depend on them.
    private val showRequests = 3

    @Test
    fun showRequestsGoTogether() = runBlocking {
        expected = CountDownLatch(showRequests)
        val show = data.details.show(id)
        assertTrue(show is Outcome.Success, "$show")
    }

    @Test
    fun showWithoutSeasonsOrStartEpisode() = runBlocking {
        expected = CountDownLatch(showRequests)
        status = { path, _ -> if (path.endsWith("/Seasons") || path == "/Items") 500 else 200 }
        val show = data.details.show(id)
        assertTrue(show is Outcome.Success, "$show")
        assertEquals(emptyList(), show.value.seasons)
        assertEquals(null, show.value.startEpisode)
    }

    @Test
    fun showFailsWithoutItsItemOrWhenSignedOut() = runBlocking {
        expected = CountDownLatch(showRequests)
        status = { path, _ -> if (path.startsWith("/Items/")) 500 else 200 }
        assertEquals(Outcome.Failure(DataError.Unexpected), data.details.show(id))
        expected = CountDownLatch(showRequests)
        status = { path, _ -> if (path.endsWith("/Seasons")) 401 else 200 }
        assertEquals(Outcome.Failure(DataError.Unauthorized), data.details.show(id))
    }

    @Test
    fun personRequestsGoTogetherAndAFailedListIsEmpty() = runBlocking {
        expected = CountDownLatch(4)
        status = { path, query ->
            if (path == "/Items" && "includeItemTypes=Movie" in query) 500 else 200
        }
        val person = data.details.person(id)
        assertTrue(person is Outcome.Success, "$person")
        assertEquals(emptyList(), person.value.films)
    }

    @Test
    fun continueWatchingRequestsGoTogether() = runBlocking {
        expected = CountDownLatch(3)
        val row = data.home.continueWatching()
        assertTrue(row is Outcome.Success, "$row")
    }

    @Test
    fun featuredLibrariesGoTogetherAndOneFailureIsNoSlide() = runBlocking {
        val libraries =
            listOf(
                Library("00000000000000000000000000000010", "A", LibraryKind.Movies),
                Library("00000000000000000000000000000011", "B", LibraryKind.Shows),
            )
        expected = CountDownLatch(2)
        status = { _, query -> if ("000000000010" in query) 500 else 200 }
        assertEquals(Outcome.Success(emptyList()), data.home.featured(libraries))
        expected = CountDownLatch(2)
        status = { _, _ -> 500 }
        assertEquals(Outcome.Failure(DataError.Unexpected), data.home.featured(libraries))
    }
}
