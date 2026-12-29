package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Server
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking

/**
 * The search of servers on the local network, against a UDP socket of localhost that answers as a
 * Jellyfin server does. The real search sends its message to every device of the network.
 */
class ServerSearchTest {
    private val localhost = InetAddress.getByName("127.0.0.1")
    private val network = DatagramSocket(0, localhost)

    @AfterTest fun stop() = network.close()

    private val messages = CopyOnWriteArrayList<String>()

    /** Waits for the message of the search, then sends [answers] to where it came from. */
    private fun answering(vararg answers: String): Thread = thread {
        val packet = DatagramPacket(ByteArray(1024), 1024)
        network.receive(packet)
        messages += packet.data.decodeToString(0, packet.length)
        for (answer in answers) {
            val bytes = answer.toByteArray()
            network.send(DatagramPacket(bytes, bytes.size, packet.address, packet.port))
        }
    }

    private fun search() = runBlocking {
        UdpServerSearch(Dispatchers.IO, localhost, network.localPort, answerTimeoutMs = 100)
            .servers()
            .toList()
    }

    private fun server(id: String, name: String) =
        """{"Address":"http://192.168.1.20:8096","Id":"$id","Name":"$name","EndpointAddress":null}"""

    @Test
    fun eachServerThatAnswersIsFoundOnce() {
        val answers =
            answering(server("a", "Home"), "not json", server("a", "Home"), server("b", "Other"))
        val found = search()
        answers.join(5_000)
        assertEquals(listOf("who is JellyfinServer?"), messages)
        assertEquals(
            listOf(
                Server("a", "Home", "http://192.168.1.20:8096"),
                Server("b", "Other", "http://192.168.1.20:8096"),
            ),
            found,
        )
    }

    @Test
    fun noAnswerEndsTheSearchWithNothing() {
        assertEquals(emptyList(), search())
    }

    @Test
    fun anAnswerThatIsNotAServersIsNone() {
        assertEquals(
            Server("a", "Home", "http://192.168.1.20:8096"),
            serverOf(server("a", "Home")),
        )
        assertNull(serverOf("""{"Address":"http://192.168.1.20:8096","Name":"Home"}"""))
        assertNull(serverOf("who is JellyfinServer?"))
    }
}
