package dev.naison.crossfin.data.jellyfin

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.nio.file.Files
import java.time.LocalDate
import java.util.Collections
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Home screen settings reach the server's requests: next up cutoff and played filter. */
class HomeSettingsRequestsTest {
    init {
        useAndroidLog()
    }

    /** Path and decoded query of each request. */
    private val requests = Collections.synchronizedList(mutableListOf<Pair<String, String>>())

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/") { exchange ->
            val path = exchange.requestURI.path
            requests += path to URLDecoder.decode(exchange.requestURI.rawQuery.orEmpty(), "UTF-8")
            val body = (if (path.endsWith("/Latest")) "[]" else """{"Items":[],"TotalRecordCount":0,"StartIndex":0}""").toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        start()
    }

    private val data = JellyfinData(
        testJellyfin(),
        PreferenceDataStoreFactory.create { Files.createTempDirectory("store").resolve("test.preferences_pb").toFile() },
        "Crossfin host test",
    ).also {
        val address = "http://127.0.0.1:${server.address.port}"
        runBlocking { it.connection.signIn(StoredAccount("s", "Server", address, "00000000000000000000000000000001", "One", "t")) }
    }

    @AfterTest
    fun stop() {
        data.connection.signOut()
        server.stop(0)
    }

    private fun query(path: String) = requests.single { it.first.endsWith(path) }.second

    @Test
    fun keepAShowInContinueWatchingIsTheNextUpCutoff() = runBlocking {
        data.home.continueWatching(keepDays = 30)
        assertTrue("nextUpDateCutoff=${LocalDate.now().minusDays(30)}T" in query("/Shows/NextUp"), query("/Shows/NextUp"))
        requests.clear()
        data.home.continueWatching(keepDays = null)
        assertFalse("nextUpDateCutoff" in query("/Shows/NextUp"))
    }

    @Test
    fun hideWatchedAsksOnlyWhatIsNotPlayed() = runBlocking {
        val library = "00000000000000000000000000000010"
        data.home.latest(library, hideWatched = true)
        assertTrue("isPlayed=false" in query("/Items/Latest"), query("/Items/Latest"))
        requests.clear()
        data.home.latest(library, hideWatched = false)
        assertFalse("isPlayed" in query("/Items/Latest"))
        assertEquals(1, requests.size)
    }
}
