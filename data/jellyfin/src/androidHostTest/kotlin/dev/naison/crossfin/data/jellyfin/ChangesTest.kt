package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Secret
import java.io.DataInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The changes the server announces, over a real WebSocket: a local server that sends what the test
 * gives it.
 */
class ChangesTest {
    private val server = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
    private val connections = LinkedBlockingQueue<Socket>()

    /** The lines of the request that opened each connection. */
    private val requests = ConcurrentHashMap<Socket, List<String>>()

    init {
        thread(isDaemon = true) {
            while (!server.isClosed) try {
                val socket = server.accept()
                socket.soTimeout = 10_000
                val request = socket.getInputStream().bufferedReader()
                val lines = generateSequence { request.readLine() }.takeWhile { it.isNotEmpty() }
                requests[socket] = lines.toList()
                val key =
                    requests
                        .getValue(socket)
                        .first { it.startsWith("Sec-WebSocket-Key:", ignoreCase = true) }
                        .substringAfter(':')
                        .trim()
                val hash =
                    MessageDigest.getInstance("SHA-1")
                        .digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray())
                val accept = Base64.getEncoder().encodeToString(hash)
                socket
                    .getOutputStream()
                    .write(
                        "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: $accept\r\n\r\n"
                            .toByteArray(),
                    )
                // The server speaks first: the app is connected once it has a message.
                socket.say("""{"MessageType":"ForceKeepAlive","MessageId":"$ID","Data":60}""")
                connections += socket
            } catch (_: Exception) {
                // A connection that fails: the next one is served.
            }
        }
    }

    /** One text frame. */
    private fun Socket.say(text: String) {
        val bytes = text.toByteArray()
        val size =
            if (bytes.size < 126) byteArrayOf(bytes.size.toByte())
            else byteArrayOf(126, (bytes.size shr 8).toByte(), bytes.size.toByte())
        getOutputStream().write(byteArrayOf(0x81.toByte()) + size + bytes)
        getOutputStream().flush()
    }

    /** The next text frame of the app. */
    private fun Socket.hear(): String {
        val input = DataInputStream(getInputStream())
        while (true) {
            val text = input.readUnsignedByte() and 0x0F == 1
            val size =
                (input.readUnsignedByte() and 0x7F).let {
                    if (it == 126) input.readUnsignedShort() else it
                }
            val mask = ByteArray(4).also(input::readFully)
            val bytes = ByteArray(size).also(input::readFully)
            if (text)
                return ByteArray(size) { (bytes[it].toInt() xor mask[it % 4].toInt()).toByte() }
                    .decodeToString()
        }
    }

    private fun connection() =
        assertNotNull(connections.poll(10, TimeUnit.SECONDS), "the app did not connect")

    private val data = testData()
    private val scope = CoroutineScope(Dispatchers.Default)
    private val changes = Channel<Unit>(Channel.UNLIMITED)

    @AfterTest
    fun stop() {
        scope.cancel()
        server.close()
    }

    private fun follow() {
        scope.launch { data.changes.changes.collect { changes.send(it) } }
    }

    private suspend fun signIn() =
        data.connection.signIn(
            StoredAccount(
                "s",
                "Server",
                "http://127.0.0.1:${server.localPort}",
                "00000000000000000000000000000001",
                "One",
                Secret("t"),
            ),
        )

    private suspend fun oneChange() {
        withTimeout(10_000) { changes.receive() }
        assertNull(withTimeoutOrNull(300) { changes.receive() }, "one change only")
    }

    @Test
    fun libraryAndWatchStateMessagesAreChangesTheOthersAreNot() = runBlocking {
        follow()
        signIn()
        val socket = connection()
        socket.say("""{"MessageType":"RestartRequired","MessageId":"$ID"}""")
        assertNull(withTimeoutOrNull(500) { changes.receive() })
        socket.say(LIBRARY_CHANGED)
        oneChange()
        socket.say(
            """{"MessageType":"UserDataChanged","MessageId":"$ID","Data":{"UserId":"$ID","UserDataList":[]}}""",
        )
        oneChange()
    }

    /** As the Jellyfin SDK the app used before: the server's path, the header, no parameter. */
    @Test
    fun theSocketIsOpenedWithTheAuthorizationHeaderAndNoTokenInItsUrl() = runBlocking {
        follow()
        signIn()
        val request = requests.getValue(connection())
        assertEquals("GET /socket HTTP/1.1", request.first())
        val authorization = request.single { it.startsWith("Authorization:", ignoreCase = true) }
        assertTrue("MediaBrowser Client=\"Crossfin\"" in authorization, authorization)
        assertTrue("Token=\"t\"" in authorization, authorization)
    }

    @Test
    fun theAppSaysItIsAliveAtOnceThenAtEachHalfOfTheServersTime() = runBlocking {
        follow()
        signIn()
        val socket = connection()
        // The answer to the "ForceKeepAlive" of the connection.
        assertEquals(KEEP_ALIVE, socket.hear())
        socket.say("""{"MessageType":"ForceKeepAlive","MessageId":"$ID","Data":2}""")
        assertEquals(KEEP_ALIVE, socket.hear())
        val heard = TimeSource.Monotonic.markNow()
        assertEquals(KEEP_ALIVE, socket.hear())
        val waited = heard.elapsedNow()
        assertTrue(waited > 500.milliseconds && waited < 5.seconds, "$waited")
        // Messages the app does not know, and what is not a message, change nothing.
        socket.say("not json")
        socket.say("""{"MessageId":"$ID"}""")
        socket.say(LIBRARY_CHANGED)
        oneChange()
    }

    @Test
    fun aConnectionLostThenBackIsAChange() = runBlocking {
        follow()
        signIn()
        val first = connection()
        first.say(LIBRARY_CHANGED)
        oneChange()
        first.close()
        val second = connection()
        oneChange()
        second.say(LIBRARY_CHANGED)
        oneChange()
        assertEquals(0, connections.size)
    }

    private companion object {
        const val ID = "00000000000000000000000000000001"
        const val KEEP_ALIVE = """{"MessageType":"KeepAlive"}"""
        const val LIBRARY_CHANGED =
            """{"MessageType":"LibraryChanged","MessageId":"$ID","Data":{"FoldersAddedTo":[],"FoldersRemovedFrom":[],"ItemsAdded":["$ID"],"ItemsRemoved":[],"ItemsUpdated":[],"CollectionFolders":[],"IsEmpty":false}}"""
    }
}
