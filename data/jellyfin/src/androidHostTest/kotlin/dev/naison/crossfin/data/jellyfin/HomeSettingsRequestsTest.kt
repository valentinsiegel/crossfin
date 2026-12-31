package dev.naison.crossfin.data.jellyfin

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.time.LocalDate
import java.util.Collections
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * What Home sends to the server: next up cutoff and played filter of its settings, the queries of
 * its rows, date of a watched mark.
 */
class HomeSettingsRequestsTest {
    /** Path and decoded query of each request. */
    private val requests = Collections.synchronizedList(mutableListOf<Pair<String, String>>())

    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { exchange ->
                val path = exchange.requestURI.path
                requests +=
                    path to URLDecoder.decode(exchange.requestURI.rawQuery.orEmpty(), "UTF-8")
                val body = """{"Items":[],"TotalRecordCount":0,"StartIndex":0}""".toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            start()
        }

    private val data = signedInData("http://127.0.0.1:${server.address.port}")

    @AfterTest
    fun stop() {
        runBlocking { data.connection.signOut() }
        server.stop(0)
    }

    private fun query(path: String) = requests.single { it.first.endsWith(path) }.second

    private fun queries(path: String) =
        requests.filter { it.first.endsWith(path) }.map { it.second }

    @Test
    fun keepAShowInContinueWatchingIsTheNextUpCutoff() = runBlocking {
        data.home.continueWatching(keepDays = 30)
        assertTrue(
            "nextUpDateCutoff=${LocalDate.now().minusDays(30)}T" in query("/Shows/NextUp"),
            query("/Shows/NextUp"),
        )
        requests.clear()
        data.home.continueWatching(keepDays = null)
        assertFalse("nextUpDateCutoff" in query("/Shows/NextUp"))
    }

    @Test
    fun hideWatchedAsksOnlyWhatIsNotPlayed() = runBlocking {
        data.home.recentlyAdded(hideWatched = true)
        assertTrue(queries("/Items").all { "isPlayed=false" in it }, queries("/Items").toString())
        requests.clear()
        data.home.recentlyAdded(hideWatched = false)
        assertTrue(queries("/Items").none { "isPlayed" in it })
    }

    @Test
    fun recentlyAddedAsksFilmsAndEpisodesOfEveryLibraryByDateAdded() = runBlocking {
        data.home.recentlyAdded()
        val queries = queries("/Items")
        assertEquals(
            setOf("Movie", "Episode"),
            queries.map { it.substringAfter("includeItemTypes=").substringBefore("&") }.toSet(),
        )
        assertTrue(
            queries.all {
                "sortBy=DateCreated" in it && "sortOrder=Descending" in it && "parentId" !in it
            },
            queries.toString(),
        )
    }

    @Test
    fun latestFilmsAreSortedByReleaseDate() = runBlocking {
        data.home.latestFilms()
        val query = query("/Items")
        assertTrue("includeItemTypes=Movie" in query, query)
        assertTrue("sortBy=PremiereDate" in query && "sortOrder=Descending" in query, query)
        assertFalse("parentId" in query, query)
    }

    @Test
    fun latestShowsAsksTheSeasonsThatHaveAired() = runBlocking {
        data.home.latestShows()
        val query = query("/Items")
        assertTrue("includeItemTypes=Season" in query, query)
        assertTrue("sortBy=PremiereDate" in query && "sortOrder=Descending" in query, query)
        assertTrue("maxPremiereDate=${LocalDate.now()}T" in query, query)
    }

    /**
     * Else the server keeps the old date of an episode played before, which then stays in "Continue
     * watching".
     */
    @Test
    fun aWatchedMarkHasTheDate() = runBlocking {
        data.details.setWatched("00000000000000000000000000000020", watched = true)
        val (path, query) = requests.single()
        assertTrue("PlayedItems" in path, path)
        assertTrue("datePlayed=${LocalDate.now()}T" in query, query)
    }
}
