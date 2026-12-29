package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Secret
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/**
 * A request that fails: the error the app gets, and what it logs. The app logs the exception of a
 * failed request, which must hold no address, no token and no part of an answer: the ones of the
 * HTTP client and of the JSON decoder hold them.
 */
class LoggingTest {
    private val body = """{"Items":"private title"}"""
    private val server = FakeServer { request ->
        when (request.path) {
            "/unusable" -> 200 to body
            else -> request.path.drop(1).toInt() to body
        }
    }
    private val data = signedInData(server.address)
    private val api = checkNotNull(data.connection.current.value).api

    @AfterTest
    fun stop() {
        runBlocking { data.connection.signOut() }
        server.stop()
    }

    /** Fails when the text of [failure], with its causes, holds what must not be logged. */
    private fun assertLoggable(failure: RequestFailure, vararg secrets: String) {
        val logged = failure.stackTraceToString()
        for (secret in listOf(*secrets, "127.0.0.1", "tok-en", "private title")) {
            assertFalse(secret in logged, logged)
        }
    }

    private fun failureOf(api: Api, path: String): RequestFailure = runBlocking {
        assertFailsWith<RequestFailure> { api.get<BaseItemDtoQueryResult>(path) }
    }

    @Test
    fun aStatusThatIsNotASuccess() {
        fun error(status: Int) = runBlocking {
            data.connection.call { api.get<BaseItemDtoQueryResult>("/$status") }
        }
        assertEquals(Outcome.Failure(DataError.Unauthorized), error(401))
        assertEquals(Outcome.Failure(DataError.Forbidden), error(403))
        assertEquals(Outcome.Failure(DataError.NotFound), error(404))
        assertEquals(Outcome.Failure(DataError.Unexpected), error(400))
        assertEquals(Outcome.Failure(DataError.Unexpected), error(500))
        assertEquals(Outcome.Failure(DataError.Unreachable), error(502))
        assertEquals(Outcome.Failure(DataError.Unreachable), error(503))
        assertEquals(Outcome.Failure(DataError.Unreachable), error(504))
        // A redirect without its address is no answer the app can use.
        assertEquals(Outcome.Failure(DataError.Unexpected), error(302))
        assertLoggable(failureOf(api, "/404"))
    }

    @Test
    fun anAnswerThatIsNotTheExpectedJson() {
        val outcome = runBlocking {
            data.connection.call { api.get<BaseItemDtoQueryResult>("/unusable") }
        }
        assertEquals(Outcome.Failure(DataError.Unexpected), outcome)
        assertLoggable(failureOf(api, "/unusable"))
    }

    @Test
    fun noServerAtTheAddress() {
        // Nothing listens on port 1.
        val nowhere = runBlocking {
            testData().connection.api("http://127.0.0.1:1", Secret("tok-en"))
        }
        val outcome = runBlocking {
            data.connection.call { nowhere.get<BaseItemDtoQueryResult>("/Items") }
        }
        assertEquals(Outcome.Failure(DataError.Unreachable), outcome)
        assertLoggable(failureOf(nowhere, "/Items"))
        // A server that closes each connection at once: no answer, and no TLS either.
        ServerSocket(0, 5, InetAddress.getByName("127.0.0.1")).use { closing ->
            val closes =
                thread(isDaemon = true) {
                    try {
                        while (true) closing.accept().close()
                    } catch (_: IOException) {
                        // The test closed the socket.
                    }
                }
            for (protocol in listOf("http", "https")) {
                val lost = testApi("$protocol://127.0.0.1:${closing.localPort}")
                assertEquals(DataError.Unreachable, failureOf(lost, "/Items").toDataError())
                assertLoggable(failureOf(lost, "/Items"))
            }
            closing.close()
            closes.join(1_000)
        }
        // Not an address.
        val notAnAddress = testApi("http://a b")
        assertEquals(
            DataError.Unexpected,
            failureOf(notAnAddress, "/Items").also { assertLoggable(it, "a b") }.toDataError(),
        )
    }

    /** A server that takes the connection and never answers. */
    @Test
    fun aTimeoutIsUnreachableAndACancelIsNotAFailure() {
        ServerSocket(0, 5, InetAddress.getByName("127.0.0.1")).use { silent ->
            val address = "http://127.0.0.1:${silent.localPort}"
            val http = Http(OkHttp.create(), "test", "Crossfin host test")
            fun api(configure: HttpTimeoutConfig.() -> Unit) =
                Api(
                    http.client.config { install(HttpTimeout, configure) },
                    address,
                    Secret("a"),
                    "test",
                    "d",
                )
            // The whole request takes too long, then the server is silent for too long.
            val slow = api { requestTimeoutMillis = 300 }
            assertEquals(DataError.Unreachable, failureOf(slow, "/Items").toDataError())
            assertLoggable(failureOf(slow, "/Items"))
            val quiet = api { socketTimeoutMillis = 300 }
            assertEquals(DataError.Unreachable, failureOf(quiet, "/Items").toDataError())
            assertLoggable(failureOf(quiet, "/Items"))

            val waiting = http.api(address, "d")
            val scope = CoroutineScope(Dispatchers.Default)
            val request = scope.async {
                data.connection.call { waiting.get<BaseItemDtoQueryResult>("/Items") }
            }
            runBlocking {
                delay(200)
                request.cancel()
                assertFailsWith<CancellationException> { request.await() }
            }
        }
    }
}
