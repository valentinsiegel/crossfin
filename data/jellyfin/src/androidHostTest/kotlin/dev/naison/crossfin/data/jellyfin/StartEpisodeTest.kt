package dev.naison.crossfin.data.jellyfin

import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.Outcome
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * [dev.naison.crossfin.core.Show.startEpisode] against a fake server on localhost. Its show has
 * episodes 1 to 5 of season 1; [lastPlayed] is what the server answers as the most recently played
 * one.
 */
class StartEpisodeTest {
    private val showId = "00000000000000000000000000000002"
    private var lastPlayed: String? = null
    private val episodeRequests = CopyOnWriteArrayList<String>()

    private fun id(number: Int) = "000000000000000000000000000001%02d".format(number)

    private fun episode(
        number: Int,
        watched: Boolean = false,
        minutes: Int = 0,
        lastPlayedOn: String? = null,
    ) =
        """{"Id":"${id(number)}","Type":"Episode","Name":"E$number","ParentIndexNumber":1,"IndexNumber":$number,"UserData":{"PlaybackPositionTicks":${minutes * 600_000_000L},"PlayCount":0,"IsFavorite":false,"Played":$watched,${lastPlayedOn?.let { """"LastPlayedDate":"$it",""" }.orEmpty()}"Key":"k","ItemId":"${id(number)}"}}"""

    private fun season(number: Int, episodes: Int?) =
        """{"Id":"${id(number)}","Type":"Season","Name":"S$number","IndexNumber":$number,"ChildCount":$episodes}"""

    private fun list(vararg items: String?) =
        """{"Items":[${items.filterNotNull().joinToString(",")}],"TotalRecordCount":0,"StartIndex":0}"""

    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = Executors.newCachedThreadPool()
            createContext("/") { exchange ->
                val path = exchange.requestURI.path
                val rawQuery = exchange.requestURI.rawQuery.orEmpty()
                val body =
                    when {
                        path.startsWith("/Items/") ->
                            """{"Id":"$showId","Type":"Series","Name":"N"}"""
                        path == "/Items" -> list(lastPlayed)
                        path.endsWith("/Episodes") -> {
                            // The SDK writes ids with dashes.
                            val query = rawQuery.replace("-", "")
                            episodeRequests += query
                            // As the server: the list starts at startItemId; here the next episode
                            // is never watched.
                            val from = Regex("startItemId=(\\w+)").find(query)?.groupValues?.get(1)
                            val start = (1..5).firstOrNull { id(it) == from } ?: 1
                            list(*(start..5).map { episode(it) }.take(2).toTypedArray())
                        }
                        path.endsWith("/Seasons") -> {
                            assertTrue("fields=ChildCount" in rawQuery, rawQuery)
                            list(season(1, 0), season(2, 14), season(3, null))
                        }
                        else -> list()
                    }.toByteArray()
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

    @Test
    fun aSeasonWithoutEpisodesIsLeftOut() = runBlocking {
        val show = data.details.show(showId)
        assertTrue(show is Outcome.Success, "$show")
        assertEquals(listOf(2, 3), show.value.seasons.map { it.number })
        val seasons = data.details.seasons(showId)
        assertTrue(seasons is Outcome.Success, "$seasons")
        assertEquals(listOf(2, 3), seasons.value.map { it.number })
    }

    private fun start() = runBlocking {
        data.details.show(showId)
    }
        .let {
            assertTrue(it is Outcome.Success, "$it")
            it.value.startEpisode?.number
        }

    private val today = "2026-12-24T10:00:00.0000000Z"

    @Test
    fun anEpisodeInProgressIsTheStart() {
        lastPlayed = episode(3, minutes = 10, lastPlayedOn = today)
        assertEquals(3, start())
        assertEquals(emptyList(), episodeRequests)
    }

    @Test
    fun aWatchedEpisodeInProgressIsTheStart() {
        lastPlayed = episode(3, watched = true, minutes = 10, lastPlayedOn = today)
        assertEquals(3, start())
    }

    /** The server keeps no position for a stop in the first minutes. */
    @Test
    fun anEpisodeStoppedEarlyIsTheStart() {
        lastPlayed = episode(3, lastPlayedOn = today)
        assertEquals(3, start())
    }

    @Test
    fun afterAFinishedEpisodeTheStartIsTheNextInOrder() {
        lastPlayed = episode(3, watched = true, lastPlayedOn = today)
        assertEquals(4, start())
        assertTrue("startItemId=${id(3)}" in episodeRequests.single(), "$episodeRequests")
    }

    @Test
    fun afterTheLastEpisodeTheStartIsTheFirst() {
        lastPlayed = episode(5, watched = true, lastPlayedOn = today)
        assertEquals(1, start())
    }

    /** Sorted by play date, the server still answers an episode. */
    @Test
    fun aShowNeverPlayedStartsAtTheFirst() {
        lastPlayed = episode(4)
        assertEquals(1, start())
        assertTrue("season=1" in episodeRequests.single(), "$episodeRequests")
    }
}
