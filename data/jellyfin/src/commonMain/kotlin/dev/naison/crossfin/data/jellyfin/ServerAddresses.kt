package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Server
import io.ktor.http.HttpMethod
import kotlin.time.Duration
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

// How the app finds a server from what the user typed: the rules of the Jellyfin SDK, which the
// app used before (AddressCandidateHelper and RecommendedServerDiscovery, 1.9.4).

private const val HTTP_PORT = 80
private const val HTTPS_PORT = 443

/** The ports a Jellyfin server listens on by default, for http and for https. */
private const val JELLYFIN_HTTP_PORT = 8096
private const val JELLYFIN_HTTPS_PORT = 8920

/** What ends the host and port of an address. */
private val HOST_END = charArrayOf('/', '\\', '?', '#')

// What OkHttp, which read the address for the SDK, encoded in a path, and after it (HttpUrl).
private const val PATH_ENCODED = " \"<>^`{}|"
private const val AFTER_PATH_ENCODED = " \"'<>"

/** An http or https address. [rest]: the path, never empty, with what follows it. */
private data class Address(
    val https: Boolean,
    val userInfo: String,
    val host: String,
    val port: Int,
    val rest: String,
) {
    val defaultPort
        get() = if (https) HTTPS_PORT else HTTP_PORT

    val path
        get() = rest.substringBefore('?').substringBefore('#')

    /** https first, then the protocol's own port, then Jellyfin's http port. */
    val score: Int
        get() =
            (if (https) 5 else -5) +
                when (port) {
                    JELLYFIN_HTTP_PORT -> 2
                    JELLYFIN_HTTPS_PORT -> -1
                    defaultPort -> 3
                    else -> 0
                }

    override fun toString(): String =
        (if (https) "https://" else "http://") +
            userInfo +
            host +
            (if (port == defaultPort) "" else ":$port") +
            rest
}

private fun String.isHost(): Boolean =
    if (startsWith('[')) {
        // An IPv6 address.
        length > 2 && endsWith(']') && substring(1, length - 1).all { it in "0123456789abcdef:." }
    } else {
        isNotEmpty() && none { it <= ' ' || it == '\u007f' || it in "#%/:?@[\\]" }
    }

/** [text], which starts with http:// or https://, or null when it is not an address. */
private fun addressOf(text: String): Address? {
    val https = text.startsWith("https://", ignoreCase = true)
    val afterProtocol = text.substringAfter("://").trimStart('/', '\\')
    val hostEnd = afterProtocol.indexOfAny(HOST_END).takeIf { it >= 0 } ?: afterProtocol.length
    val hostAndPort = afterProtocol.substring(0, hostEnd).substringAfterLast('@')
    val userInfo = afterProtocol.substring(0, hostEnd).removeSuffix(hostAndPort)
    // The colons of an IPv6 address are inside its brackets.
    val colon = hostAndPort.indexOf(':', startIndex = hostAndPort.lastIndexOf(']') + 1)
    val host = (if (colon < 0) hostAndPort else hostAndPort.substring(0, colon)).lowercase()
    val portText = if (colon < 0) "" else hostAndPort.substring(colon + 1)
    val port =
        if (portText.isEmpty()) if (https) HTTPS_PORT else HTTP_PORT
        else portText.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
    if (!host.isHost()) return null
    val rest = afterProtocol.substring(hostEnd)
    val pathEnd = rest.indexOfAny(charArrayOf('?', '#')).takeIf { it >= 0 } ?: rest.length
    val path = rest.substring(0, pathEnd).replace('\\', '/').ifEmpty { "/" }
    return Address(
        https,
        userInfo,
        host,
        port,
        path.canonical(PATH_ENCODED) + rest.substring(pathEnd).canonical(AFTER_PATH_ENCODED),
    )
}

/**
 * The addresses to try for what the user typed, the one to prefer first: with https for an address
 * without it or with http, then with Jellyfin's ports for an address without a port. Empty when
 * [input] is not an address.
 */
internal fun addressCandidates(input: String): List<String> {
    val typed = input.trim()
    if (typed.isEmpty()) return emptyList()
    val withProtocol =
        if (
            typed.startsWith("http://", ignoreCase = true) ||
                typed.startsWith("https://", ignoreCase = true)
        )
            typed
        else "http://$typed"
    val candidates = linkedSetOf(addressOf(withProtocol) ?: return emptyList())
    candidates
        .filterNot { it.https }
        .forEach {
            candidates +=
                it.copy(https = true, port = if (it.port == HTTP_PORT) HTTPS_PORT else it.port)
        }
    candidates
        .filter { it.port == it.defaultPort }
        .forEach {
            candidates += it.copy(port = JELLYFIN_HTTP_PORT)
            if (it.https) candidates += it.copy(port = JELLYFIN_HTTPS_PORT)
        }
    return candidates
        .sortedByDescending { it.score }
        .map { "$it".trimEnd('/') + if (it.path.trimEnd('/').isEmpty()) "" else "/" }
}

/** What the server's public information names a Jellyfin server. */
private const val PRODUCT_NAME = "Jellyfin Server"

/** The oldest server version the SDK took, and the version of its API. */
private val MINIMUM_VERSION = listOf(12, 0, 0, 0)
private val API_VERSION = listOf(12, 4, 0, 0)

private const val SLOW_ANSWER_MS = 1_500
private const val SIMULTANEOUS_PROBES = 3

/** "12.4.1" or "12.4.1.0" as four numbers, or null. */
private fun versionOf(text: String): List<Int>? {
    val parts = text.split('.').map { it.toIntOrNull() ?: return null }
    return if (parts.size in 3..4) parts + List(4 - parts.size) { 0 } else null
}

private fun List<Int>.isBefore(other: List<Int>): Boolean {
    val (mine, theirs) = zip(other).firstOrNull { (a, b) -> a != b } ?: return false
    return mine < theirs
}

/** The answer of one address: [info] is null when it gave none the app can read. */
private class Probe(val address: String, val info: PublicSystemInfo?, val time: Duration) {
    private val version = info?.version?.let(::versionOf)

    /** A Jellyfin server of a version the SDK took (its scores GOOD and GREAT). */
    val isServer = info?.productName == PRODUCT_NAME && version?.isBefore(MINIMUM_VERSION) == false

    /** A server with nothing against it: not older than the SDK's API and not slow (GREAT). */
    val isBest =
        isServer &&
            version?.isBefore(API_VERSION) == false &&
            time.inWholeMilliseconds <= SLOW_ANSWER_MS
}

private suspend fun Http.probed(address: String): Probe {
    val start = TimeSource.Monotonic.markNow()
    val info =
        try {
            val api = probe(address)
            val answer = api.request(HttpMethod.Get, api.urlOf("/System/Info/Public"))
            if (answer.status.value == 200) answer.read<PublicSystemInfo>() else null
        } catch (e: CancellationException) {
            throw e
        } catch (_: RequestFailure) {
            null
        }
    return Probe(address, info, start.elapsedNow())
}

/**
 * The server to use among [candidates], which are in the order of [addressCandidates]: the first
 * one with nothing against it, else the first one that is slow or older than the SDK's API. Null
 * when none is a Jellyfin server, or when the one chosen gives no id.
 */
internal suspend fun Http.bestServer(candidates: List<String>): Server? {
    val simultaneous = Semaphore(SIMULTANEOUS_PROBES)
    val probes = coroutineScope {
        candidates.map { async { simultaneous.withPermit { probed(it) } } }.awaitAll()
    }
    val best = probes.firstOrNull { it.isBest } ?: probes.firstOrNull { it.isServer }
    val id = best?.info?.id ?: return null
    return Server(id = id, name = best.info.serverName.orEmpty(), address = best.address)
}
