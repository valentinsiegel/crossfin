package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.ConnectResult
import dev.naison.crossfin.core.Server
import io.ktor.client.engine.okhttp.OkHttp
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/**
 * From what the user typed to a server: the rules of the Jellyfin SDK the app used before (1.9.4).
 * The expected candidates were printed by the SDK before it was taken out.
 */
class ServerAddressesTest {
    /**
     * The candidates of an address typed without a scheme and without a port: https before http,
     * each with the server's own ports.
     */
    private fun everyPort(host: String, path: String = "") =
        "https://$host$path https://$host:8096$path https://$host:8920$path " +
            "http://$host$path http://$host:8096$path"

    private val candidates =
        mapOf(
            "192.168.1.20" to everyPort("192.168.1.20"),
            "192.168.1.20:8096" to "https://192.168.1.20:8096 http://192.168.1.20:8096",
            "192.168.1.20:8920" to "https://192.168.1.20:8920 http://192.168.1.20:8920",
            "192.168.1.20:80" to everyPort("192.168.1.20"),
            "192.168.1.20:443" to
                "https://192.168.1.20 https://192.168.1.20:8096 https://192.168.1.20:8920 http://192.168.1.20:443",
            "http://192.168.1.20" to everyPort("192.168.1.20"),
            "https://192.168.1.20" to
                "https://192.168.1.20 https://192.168.1.20:8096 https://192.168.1.20:8920",
            "HTTP://Example.COM" to everyPort("example.com"),
            "HTTPS://Example.COM:443/" to
                "https://example.com https://example.com:8096 https://example.com:8920",
            "example.com/jellyfin" to everyPort("example.com", "/jellyfin/"),
            "example.com/jellyfin/" to everyPort("example.com", "/jellyfin/"),
            "https://example.com:8443/jf" to "https://example.com:8443/jf/",
            "example.com:8096/a/b/" to "https://example.com:8096/a/b/ http://example.com:8096/a/b/",
            "localhost" to everyPort("localhost"),
            "jellyfin.local." to everyPort("jellyfin.local."),
            "host_name" to everyPort("host_name"),
            "[::1]" to everyPort("[::1]"),
            "[::1]:8096" to "https://[::1]:8096 http://[::1]:8096",
            "[2001:DB8::1]" to everyPort("[2001:db8::1]"),
            "user:pw@host" to everyPort("user:pw@host"),
            "user@host:8096" to "https://user@host:8096 http://user@host:8096",
            "host:" to everyPort("host"),
            "host:080" to everyPort("host"),
            "http://host:65535" to "https://host:65535 http://host:65535",
            "http://example.com//" to everyPort("example.com"),
            "EXAMPLE.com/Path" to everyPort("example.com", "/Path/"),
            "host/a b" to everyPort("host", "/a%20b/"),
            "host/%41" to everyPort("host", "/%41/"),
            "host/é" to everyPort("host", "/%C3%A9/"),
            "example.com?x=1" to everyPort("example.com", "/?x=1"),
            "example.com/jf?x=1" to everyPort("example.com", "/jf?x=1/"),
            "http://example.com:8096?" to "https://example.com:8096/? http://example.com:8096/?",
            "http:/host" to everyPort("http", "/host/"),
            "ftp://host" to everyPort("ftp", "//host/"),
        )

    @Test
    fun theCandidatesAndTheirOrderAreTheSdks() {
        for ((typed, expected) in candidates) {
            assertEquals(expected.split(' '), addressCandidates(typed), typed)
        }
        // Spaces around what was typed do not count.
        assertEquals(addressCandidates("192.168.1.20"), addressCandidates("  192.168.1.20 "))
    }

    @Test
    fun whatIsNotAnAddressHasNoCandidate() {
        val typed =
            listOf(
                "http://[",
                "host:99999",
                "host:0",
                "http://host:65536",
                "http://host:abc",
                "a b",
                "",
                " ",
                "http://",
                "https://",
                "http:host",
            )
        for (text in typed) assertEquals(emptyList(), addressCandidates(text), text)
    }

    /** What each fake server answers to GET /System/Info/Public: a status and a body. */
    private val servers = mutableListOf<FakeServer>()

    private fun server(status: Int = 200, body: String): String = FakeServer {
        status to body
    }
        .also { servers += it }
        .address

    private fun info(
        version: String? = "12.4.0",
        product: String = "Jellyfin Server",
        id: String? = "abc",
    ) =
        """{"LocalAddress":"http://192.168.1.20:8096","ServerName":"Home","ProductName":"$product"""" +
            (version?.let { ""","Version":"$it"""" } ?: "") +
            (id?.let { ""","Id":"$it"""" } ?: "") +
            ""","OperatingSystem":"","StartupWizardCompleted":true}"""

    @AfterTest fun stop() = servers.forEach { it.stop() }

    private val http = Http(OkHttp.create(), "test", "Crossfin host test")

    private fun best(vararg addresses: String): Server? = runBlocking {
        http.bestServer(addresses.toList())
    }

    @Test
    fun aServerOfTheSdksVersionIsFoundWithItsIdNameAndAddress() {
        val address = server(body = info())
        assertEquals(Server("abc", "Home", address), best(address))
        // The probe says who asks, without a token, and follows the SDK's device id rule.
        val request = servers.single().requests.single()
        assertEquals("GET /System/Info/Public", "${request.method} ${request.path}")
        assertEquals(
            "MediaBrowser Client=\"Crossfin\", Version=\"test\", DeviceId=\"crossfin\", " +
                "Device=\"Crossfin+host+test\"",
            request.headers["authorization"],
        )
    }

    @Test
    fun versionsAsTheSdkReadsThem() {
        fun found(version: String?) = best(server(body = info(version))) != null
        assertEquals(true, found("12.4.0"))
        assertEquals(true, found("12.4.1.0"))
        assertEquals(true, found("13.0.0"))
        // Older than the SDK's API, not older than its minimum: still a server to use.
        assertEquals(true, found("12.0.0"))
        assertEquals(true, found("12.3.9"))
        assertEquals(false, found("11.9.9"))
        assertEquals(false, found("10.11.0"))
        // Not three or four numbers.
        assertEquals(false, found("12.4"))
        assertEquals(false, found("12.4.0-rc1"))
        assertEquals(false, found("12.4.0.0.1"))
        assertEquals(false, found(null))
    }

    @Test
    fun whatIsNotAJellyfinServerIsNotFound() {
        assertEquals(null, best(server(body = info(product = "Emby Server"))))
        assertEquals(null, best(server(body = info(product = "jellyfin server"))))
        assertEquals(null, best(server(body = "<html></html>")))
        assertEquals(null, best(server(status = 404, body = "")))
        assertEquals(null, best(server(status = 500, body = info())))
        // Only 200 counts, as in the SDK.
        assertEquals(null, best(server(status = 203, body = info())))
        // Nothing listens on port 1.
        assertEquals(null, best("http://127.0.0.1:1"))
        assertEquals(null, best())
    }

    @Test
    fun aRedirectIsNotFollowed() {
        val target = FakeServer { 200 to info() }.also { servers += it }
        val redirect = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        val answers =
            thread(isDaemon = true) {
                try {
                    while (true) {
                        redirect.accept().use { socket ->
                            val lines = socket.getInputStream().bufferedReader()
                            // The request, to its empty line.
                            val request = generateSequence { lines.readLine() }
                            check(request.takeWhile { it.isNotEmpty() }.toList().isNotEmpty())
                            socket
                                .getOutputStream()
                                .write(
                                    "HTTP/1.1 302 Found\r\nLocation: ${target.address}/System/Info/Public\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                                        .toByteArray(),
                                )
                        }
                    }
                } catch (_: IOException) {
                    // The test closed the socket.
                }
            }
        try {
            assertEquals(null, best("http://127.0.0.1:${redirect.localPort}"))
            assertEquals(0, target.requests.size)
        } finally {
            redirect.close()
            answers.join(1_000)
        }
    }

    /** The first candidate with nothing against it, else the first one that is only older. */
    @Test
    fun theFirstBestCandidateIsChosen() {
        val older = server(body = info("12.1.0", id = "older"))
        val current = server(body = info(id = "current"))
        val second = server(body = info(id = "second"))
        val other = server(body = info(product = "Other", id = "other"))
        assertEquals("current", best(other, older, current, second)?.id)
        assertEquals("older", best(other, older)?.id)
        // The one chosen has no id: no server, as before.
        val noId = server(body = info(id = null))
        assertEquals(null, best(noId, current))
        assertEquals("current", best(current, noId)?.id)
    }

    @Test
    fun connectTriesTheCandidatesAndTellsThemWhenNothingAnswers() = runBlocking {
        val data = testData()
        val address = server(body = info())
        assertEquals(
            ConnectResult.Found(Server("abc", "Home", address)),
            data.accounts.connect(address),
        )
        assertEquals(
            ConnectResult.NotFound(listOf("https://127.0.0.1:1", "http://127.0.0.1:1")),
            data.accounts.connect(" 127.0.0.1:1 "),
        )
        assertEquals(ConnectResult.NotFound(emptyList()), data.accounts.connect("a b"))
    }
}
