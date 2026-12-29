package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Secret
import io.ktor.http.HttpMethod
import java.net.URLDecoder
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * An answer that sends the app to another address, and an answer that is not labelled as JSON. The
 * fake server answers `/<status>` with that status and the address `/there`.
 */
class RedirectsTest {
    private val server =
        FakeServer(
            headers = { request ->
                when {
                    request.path == "/there" -> mapOf("Content-Type" to "text/html")
                    request.path == "/elsewhere" ->
                        mapOf(
                            "Location" to
                                URLDecoder.decode(request.query.substringAfter("to="), "UTF-8"),
                        )
                    else -> mapOf("Location" to "/there?moved=1")
                }
            },
        ) { request ->
            when (request.path) {
                "/there" -> 200 to "true"
                "/elsewhere" -> 302 to ""
                else -> request.path.drop(1).toInt() to ""
            }
        }

    private val api = runBlocking { testData().connection.api(server.address, Secret("t")) }

    @AfterTest fun stop() = server.stop()

    /** The request that arrived at the new address, after the one that was redirected. */
    private fun followed(): FakeServer.Request {
        val (first, second) = server.requests
        assertFalse(first.path == "/there")
        assertEquals("/there", second.path)
        assertEquals("moved=1", second.query, "the query of the new address, not the old one")
        server.requests.clear()
        return second
    }

    @Test
    fun aGetFollowsEveryKindOfRedirectAndReadsAnAnswerThatIsNotLabelledAsJson() = runBlocking {
        for (status in listOf(301, 302, 303, 307, 308)) {
            assertTrue(api.get<Boolean>("/$status", "old" to 1), "$status")
            val request = followed()
            assertEquals("GET", request.method)
            assertTrue("Token=\"t\"" in request.headers.getValue("authorization"))
        }
    }

    /**
     * 307 and 308: the same request again, as OkHttp did for the Jellyfin SDK. 301, 302 and 303:
     * Ktor sends the POST and its body again, where OkHttp sent a GET without body.
     */
    @Test
    fun aPostIsSentAgainWithItsBody() = runBlocking {
        val body = PlaybackStopInfo("i", "s", 1, "p", failed = false)
        for (status in listOf(301, 302, 303, 307, 308)) {
            api.post("/$status", body)
            val request = followed()
            assertEquals("POST", request.method, "$status")
            assertEquals(JSON.encodeToString(body), request.body, "$status")
            assertEquals("application/json; charset=utf-8", request.headers["content-type"])
        }
        // Without a body too.
        api.request(HttpMethod.Post, api.urlOf("/307"))
        assertEquals("POST", followed().method)
        api.request(HttpMethod.Delete, api.urlOf("/308"))
        assertEquals("DELETE", followed().method)
    }

    /** "localhost" and "127.0.0.1" are two hosts for the client. */
    @Test
    fun aRedirectToAnotherHostDoesNotGetTheToken() = runBlocking {
        val other = server.address.replace("127.0.0.1", "localhost")
        assertTrue(api.get<Boolean>("/elsewhere", "to" to "$other/there?moved=1"))
        val (first, second) = server.requests
        assertTrue("authorization" in first.headers)
        assertEquals("/there", second.path)
        assertFalse("authorization" in second.headers)
    }
}
