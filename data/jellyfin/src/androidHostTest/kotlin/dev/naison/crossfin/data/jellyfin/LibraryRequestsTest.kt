package dev.naison.crossfin.data.jellyfin

import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryFilters
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.LibrarySort
import dev.naison.crossfin.core.LibraryView
import dev.naison.crossfin.core.Outcome
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.util.Collections
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/** What a library sends to the server for its sort and its filters ("Sort and filter"). */
class LibraryRequestsTest {
    /** The decoded values of each parameter, for each request. */
    private val requests = Collections.synchronizedList(mutableListOf<Map<String, List<String>>>())

    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { exchange ->
                requests +=
                    exchange.requestURI.rawQuery
                        .orEmpty()
                        .split("&")
                        .filter { it.isNotEmpty() }
                        .map { it.substringBefore("=") to it.substringAfter("=") }
                        .groupBy({ it.first }, { URLDecoder.decode(it.second, "UTF-8") })
                val body =
                    if (exchange.requestURI.path.endsWith("/Filters"))
                        """{"Genres":["Drama","action","Comedy"],"Years":[1999,2014,1990,2010]}"""
                    else """{"Items":[],"TotalRecordCount":0,"StartIndex":0}"""
                val bytes = body.toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
            start()
        }

    private val data = signedInData("http://127.0.0.1:${server.address.port}")
    private val films = library(LibraryKind.Films)
    private val view =
        LibraryView(
            watched = false,
            genres = setOf("Drama", "Action & Adventure"),
            decades = setOf(1990, 2010),
        )

    private fun library(kind: LibraryKind) =
        Library("00000000000000000000000000000010", "Library", kind)

    @AfterTest
    fun stop() {
        runBlocking { data.connection.signOut() }
        server.stop(0)
    }

    /** The sort sent for [sort] in a library of [kind]. */
    private fun sortOf(sort: LibrarySort, kind: LibraryKind): Pair<List<String>?, List<String>?> {
        requests.clear()
        runBlocking { data.library.items(library(kind), LibraryView(sort), 0, 20) }
        return requests.single().let { it["sortBy"] to it["sortOrder"] }
    }

    @Test
    fun eachSortThenTheName() {
        val down = listOf("Descending", "Ascending")
        assertEquals(
            listOf("SortName") to listOf("Ascending"),
            sortOf(LibrarySort.Name, LibraryKind.Films),
        )
        assertEquals(
            listOf("PremiereDate", "SortName") to down,
            sortOf(LibrarySort.ReleaseDate, LibraryKind.Films),
        )
        assertEquals(
            listOf("CommunityRating", "SortName") to down,
            sortOf(LibrarySort.Rating, LibraryKind.Films),
        )
        assertEquals(
            listOf("DateCreated", "SortName") to down,
            sortOf(LibrarySort.RecentlyAdded, LibraryKind.Films),
        )
        assertEquals(
            listOf("DateLastContentAdded", "SortName") to down,
            sortOf(LibrarySort.RecentlyAdded, LibraryKind.Shows),
            "a show is added again with each episode",
        )
        assertEquals(
            listOf("DateCreated", "SortName") to down,
            sortOf(LibrarySort.RecentlyAdded, LibraryKind.Mixed),
        )
    }

    @Test
    fun theTitlesAndTheLettersHaveTheSameFilters() = runBlocking {
        data.library.items(films, view, 0, 20)
        data.library.letterStarts(films, view)
        data.library.indexOfLetter(films, view, 'M')
        assertEquals(3, requests.size)
        requests.forEach {
            assertEquals(listOf("false"), it["isPlayed"])
            assertEquals(listOf("Drama|Action & Adventure"), it["genres"])
            assertEquals(((1990..1999) + (2010..2019)).map(Int::toString), it["years"])
        }
    }

    @Test
    fun noFilterSendsNone() = runBlocking {
        data.library.items(films, LibraryView(), 0, 20)
        assertEquals(
            emptySet(),
            requests.single().keys intersect setOf("isPlayed", "genres", "years"),
        )
    }

    @Test
    fun theGenresAreSortedAndTheYearsBecomeDecades() = runBlocking {
        assertEquals(
            Outcome.Success(
                LibraryFilters(listOf("action", "Comedy", "Drama"), listOf(2010, 1990)),
            ),
            data.library.filters(films),
        )
    }
}
