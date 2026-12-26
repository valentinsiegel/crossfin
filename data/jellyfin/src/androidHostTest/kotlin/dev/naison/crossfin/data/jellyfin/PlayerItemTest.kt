package dev.naison.crossfin.data.jellyfin

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Neighbours
import dev.naison.crossfin.core.Outcome
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * [JellyfinPlayback.playerItem] and [JellyfinPlayback.neighbours] against a fake server on
 * localhost.
 */
class PlayerItemTest {
    init {
        useAndroidLog()
    }

    private val itemId = "00000000000000000000000000000002"
    private val showId = "00000000000000000000000000000003"
    private val requests = mutableListOf<String>()
    private var segmentsStatus = 200
    private var episodesStatus = 200

    /**
     * Answered once both requests of [JellyfinPlayback.playerItem] have arrived: they must be in
     * flight together.
     */
    private val bothArrived = CountDownLatch(2)

    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            executor = Executors.newCachedThreadPool()
            createContext("/") { exchange ->
                val path = exchange.requestURI.path
                synchronized(requests) { requests += path }
                when {
                    path.replace("-", "").endsWith(showId) && path.startsWith("/Items/") ->
                        exchange.answer(
                            200,
                            """{"Id":"$showId","Type":"Series","People":[$ACTOR]}""",
                        )
                    path.startsWith("/Items/") -> {
                        bothArrived.countDown()
                        if (!bothArrived.await(5, TimeUnit.SECONDS)) exchange.answer(500, "")
                        else
                            exchange.answer(
                                200,
                                """{"Id":"$itemId","Type":"Episode","SeriesId":"$showId","Name":"E","People":[$ACTOR,$GUEST]}""",
                            )
                    }
                    path.startsWith("/MediaSegments/") -> {
                        bothArrived.countDown()
                        bothArrived.await(5, TimeUnit.SECONDS)
                        exchange.answer(
                            segmentsStatus,
                            """{"Items":[],"TotalRecordCount":0,"StartIndex":0}""",
                        )
                    }
                    path.startsWith("/Shows/") ->
                        exchange.answer(
                            episodesStatus,
                            """{"Items":[{"Id":"$itemId","Type":"Episode"},{"Id":"00000000000000000000000000000004","Type":"Episode"}],"TotalRecordCount":2,"StartIndex":0}""",
                        )
                    else -> exchange.answer(404, "")
                }
            }
            start()
        }

    private fun HttpExchange.answer(status: Int, body: String) {
        val bytes = body.toByteArray()
        responseHeaders.add("Content-Type", "application/json")
        sendResponseHeaders(status, bytes.size.toLong())
        responseBody.use { it.write(bytes) }
    }

    private val data = signedInData("http://127.0.0.1:${server.address.port}")

    @AfterTest
    fun stop() {
        runBlocking { data.connection.signOut() }
        server.stop(0)
    }

    private fun playerItem() = runBlocking { data.playback.playerItem(itemId) }

    @Test
    fun itemAndSegmentsAreAskedTogether() {
        val result = playerItem()
        assertTrue(result is Outcome.Success, "$result")
        assertEquals(emptyList(), result.value.segments)
    }

    @Test
    fun theGuestsComeWithTheEpisodeAndTheCastFromItsShow() = runBlocking {
        val item = (playerItem() as Outcome.Success).value
        assertEquals(listOf("Guest"), item.guests.map { it.name })
        val cast = data.playback.showCast(item.item.showId!!)
        assertTrue(cast is Outcome.Success, "$cast")
        assertEquals(listOf("Actor" to "Role"), cast.value.map { it.name to it.character })
    }

    @Test
    fun failedSegmentsGiveNone() {
        for (status in listOf(404, 500, 503)) {
            segmentsStatus = status
            val result = playerItem()
            assertTrue(result is Outcome.Success, "status $status: $result")
            assertEquals(emptyList(), result.value.segments)
        }
    }

    @Test
    fun signedOutSegmentsFailTheCall() {
        segmentsStatus = 401
        assertEquals(Outcome.Failure(DataError.Unauthorized), playerItem())
    }

    @Test
    fun neighbours() = runBlocking {
        val item = (playerItem() as Outcome.Success).value.item
        val found = data.playback.neighbours(item)
        assertTrue(found is Outcome.Success, "$found")
        assertEquals(null, found.value.previous)
        assertEquals("00000000-0000-0000-0000-000000000004", found.value.next?.id)
    }

    @Test
    fun neighboursFailureStaysVisible() = runBlocking {
        val item = (playerItem() as Outcome.Success).value.item
        episodesStatus = 500
        assertEquals(Outcome.Failure(DataError.Unexpected), data.playback.neighbours(item))
    }

    @Test
    fun aFilmHasNoNeighboursWithoutARequest() = runBlocking {
        val film =
            (playerItem() as Outcome.Success).value.item.copy(kind = ItemKind.Film, showId = null)
        synchronized(requests) { requests.clear() }
        assertEquals(Outcome.Success(Neighbours(null, null)), data.playback.neighbours(film))
        assertEquals(emptyList(), synchronized(requests) { requests.toList() })
    }

    private companion object {
        const val ACTOR =
            """{"Id":"00000000000000000000000000000005","Name":"Actor","Role":"Role","Type":"Actor"}"""
        const val GUEST =
            """{"Id":"00000000000000000000000000000006","Name":"Guest","Type":"GuestStar"}"""
    }
}
