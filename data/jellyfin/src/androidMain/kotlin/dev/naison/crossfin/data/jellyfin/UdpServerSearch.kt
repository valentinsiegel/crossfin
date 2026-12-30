package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Server
import dev.naison.crossfin.core.log
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive

/**
 * The search of the Jellyfin SDK the app used before (LocalServerDiscovery, 1.9.4): one message
 * sent to every device of the local network, to which a Jellyfin server answers with its address
 * (12.4, AutoDiscoveryHost). [address] and [port]: where the message goes. [answerTimeoutMs]: how
 * long each of the 16 answers is waited for.
 */
internal class UdpServerSearch(
    private val io: CoroutineDispatcher,
    private val address: InetAddress = InetAddress.getByAddress(ByteArray(4) { -1 }),
    private val port: Int = 7359,
    private val answerTimeoutMs: Int = 500,
) : ServerSearch {
    override fun servers(): Flow<Server> = flow {
        DatagramSocket().use { socket ->
            socket.soTimeout = answerTimeoutMs
            val message = "who is JellyfinServer?".encodeToByteArray()
            try {
                socket.send(DatagramPacket(message, message.size, address, port))
            } catch (e: IOException) {
                log("server search: message not sent (${e::class.simpleName})")
            }
            val found = mutableSetOf<String>()
            repeat(MAX_ANSWERS) {
                if (!currentCoroutineContext().isActive) return@flow
                val server = answer(socket) ?: return@repeat
                if (found.add(server.id)) emit(server)
            }
        }
    }
        .flowOn(io)

    /** The next answer, or null when none comes in time or when it is not a server's. */
    private fun answer(socket: DatagramSocket): Server? {
        val packet = DatagramPacket(ByteArray(ANSWER_SIZE), ANSWER_SIZE)
        return try {
            socket.receive(packet)
            serverOf(packet.data.decodeToString(0, packet.length))
        } catch (_: SocketTimeoutException) {
            // Usual: no other server answers.
            null
        } catch (e: IOException) {
            log("server search: answer not read (${e::class.simpleName})")
            null
        }
    }

    private companion object {
        const val ANSWER_SIZE = 1024
        const val MAX_ANSWERS = 16
    }
}
