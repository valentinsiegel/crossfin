package dev.naison.crossfin

import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.AppRelease
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import java.io.File
import java.net.InetSocketAddress
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** [AndroidUpdater] against a fake server on localhost that gives [apk] as the update's file. */
@RunWith(RobolectricTestRunner::class)
class AndroidUpdaterTest {
    private val apk = ByteArray(200_000) { it.toByte() }
    private var status = 200

    private val server =
        HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/") { exchange ->
                exchange.sendResponseHeaders(status, if (status == 200) apk.size.toLong() else -1)
                exchange.responseBody.use { if (status == 200) it.write(apk) }
            }
            start()
        }

    private val context = RuntimeEnvironment.getApplication()
    private val updater = AndroidUpdater(context)

    private fun release(size: Int) =
        AppRelease(
            58,
            "0.2.58",
            emptyList(),
            "http://127.0.0.1:${server.address.port}/crossfin.apk",
            size.toLong(),
        )

    @AfterTest fun stop() = server.stop(0)

    @Test
    fun aDownloadWritesTheFileAndCountsUpToAHundred() = runBlocking {
        val progress = mutableListOf<Int>()
        assertEquals(Outcome.Success(Unit), updater.download(release(apk.size)) { progress += it })
        assertContentEquals(apk, File(context.cacheDir, "update.apk").readBytes())
        assertEquals(progress.sorted().distinct(), progress, "each percent once, going up")
        assertEquals(100, progress.last())
        assertTrue(progress.size > 1, "$progress")
    }

    @Test
    fun aFileOfAnotherSizeThanTheReleaseSaysIsAFailure() = runBlocking {
        assertEquals(
            Outcome.Failure(DataError.Unreachable),
            updater.download(release(apk.size + 1)) {},
        )
    }

    @Test
    fun anErrorStatusIsAFailure() = runBlocking {
        status = 404
        assertEquals(Outcome.Failure(DataError.Unreachable), updater.download(release(apk.size)) {})
    }

    @Test
    fun anAddressThatDoesNotAnswerIsAFailure() = runBlocking {
        server.stop(0)
        assertEquals(Outcome.Failure(DataError.Unreachable), updater.download(release(apk.size)) {})
    }

    @Test
    fun theChoicesAreKeptForTheNextStart() {
        assertTrue(updater.automatic, "automatic until changed")
        assertEquals(0, updater.announced)
        assertEquals(0, updater.installing)
        updater.automatic = false
        updater.announced = 58
        updater.installing = 58
        val again = AndroidUpdater(context)
        assertEquals(false, again.automatic)
        assertEquals(58, again.announced)
        assertEquals(58, again.installing)
    }
}
