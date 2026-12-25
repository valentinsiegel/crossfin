package dev.naison.crossfin

import com.sun.net.httpserver.HttpServer
import dev.naison.crossfin.core.AppRelease
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Outcome
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AndroidUpdaterTest {
    @Test
    fun anApkAtAnHttpAddressIsNotDownloaded() {
        val apk = byteArrayOf(1, 2, 3)
        var requests = 0
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            requests++
            exchange.sendResponseHeaders(200, apk.size.toLong())
            exchange.responseBody.use { it.write(apk) }
        }
        server.start()
        try {
            val release =
                AppRelease(
                    versionCode = 2,
                    versionName = "0.2.2",
                    notes = emptyList(),
                    apk = "http://127.0.0.1:${server.address.port}/crossfin-0.2.2.apk",
                    size = apk.size.toLong(),
                )
            val outcome = runBlocking {
                AndroidUpdater(RuntimeEnvironment.getApplication()).download(release) {}
            }
            assertEquals(Outcome.Failure(DataError.Unreachable), outcome)
            assertEquals(0, requests)
        } finally {
            server.stop(0)
        }
    }
}
