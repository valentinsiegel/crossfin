package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.Secret
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.SingleIn
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpRedirect
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.URLProtocol
import io.ktor.http.content.TextContent
import io.ktor.http.isSecure
import io.ktor.http.isSuccess
import io.ktor.http.takeFrom
import kotlin.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.serializer

/** The name the app gives the server, in the Authorization header and for its device profile. */
internal const val CLIENT_NAME = "Crossfin"

/**
 * The device id of the address probing of connect(), before any sign in: the same on every device.
 * Every other call sends the device id saved in DataStore.
 */
private const val PROBE_DEVICE_ID = "crossfin"

/** What the Jellyfin SDK, which the app used before, sent as Accept (ApiClient, 1.9.4). */
private const val ACCEPT = "application/json, application/octet-stream;q=0.9, */*;q=0.8"

/** The Content-Type the SDK's HTTP client (OkHttp) wrote for a JSON body. */
private val JSON_BODY = ContentType.parse("application/json; charset=utf-8")

/** The SDK's timeout for each step of a probe of connect() (RecommendedServerDiscovery). */
private const val PROBE_TIMEOUT_MS = 3_500L

/**
 * The app's HTTP client, the same for every server address. The platform gives the engine. Ktor's
 * Logging plugin is not installed: no address, header or body is logged.
 */
@SingleIn(AppScope::class)
@Inject
internal class Http(
    engine: HttpClientEngine,
    @Named("appVersion") private val appVersion: String,
    @Named("deviceName") private val deviceName: String,
) {
    val client =
        HttpClient(engine) {
            install(WebSockets)
            // The SDK's defaults (HttpClientOptions, 1.9.4). A WebSocket has no request timeout.
            install(HttpTimeout) {
                requestTimeoutMillis = 30_000
                connectTimeoutMillis = 6_000
                socketTimeoutMillis = 30_000
            }
            // As OkHttp did for the SDK: a redirect is followed for every method, also from https
            // to http. Ktor sends the same method and body again whatever the status, where OkHttp
            // sent a GET after 301, 302 and 303.
            install(HttpRedirect) {
                checkHttpMethod = false
                allowHttpsDowngrade = true
            }
        }

    // As the SDK: a candidate address that answers with a redirect is not a server.
    private val probes =
        HttpClient(engine) {
            followRedirects = false
            install(HttpTimeout) {
                requestTimeoutMillis = PROBE_TIMEOUT_MS
                connectTimeoutMillis = PROBE_TIMEOUT_MS
                socketTimeoutMillis = PROBE_TIMEOUT_MS
            }
        }

    private val userAgent = "$CLIENT_NAME/$appVersion"

    /** The calls to the server at [address] as the device [deviceId], as a user with a [token]. */
    fun api(address: String, deviceId: String, token: Secret? = null): Api =
        Api(
            client,
            address,
            authorization(appVersion, deviceId, deviceName, token),
            userAgent,
            deviceId,
        )

    /** As [api], for one probe of connect(). */
    fun probe(address: String): Api =
        Api(
            probes,
            address,
            authorization(appVersion, PROBE_DEVICE_ID, deviceName, token = null),
            userAgent,
            PROBE_DEVICE_ID,
        )
}

/**
 * The calls to one server as one device, and as one user when [authorization] holds a token.
 * Requests are written as the Jellyfin SDK wrote them (1.9.4), which the app used before: the
 * server reads them the same way.
 */
internal class Api(
    private val http: HttpClient,
    address: String,
    /**
     * The Authorization header of every request, also for the requests the player and the image
     * loader make themselves: no URL holds the token.
     */
    val authorization: Secret,
    private val userAgent: String,
    val deviceId: String,
) {
    private val base = address.substringBefore('#').substringBefore('?').trimEnd('/')

    /**
     * The URL of [path] on this server. A null value of [query] is left out and a list gives one
     * parameter for each of its values.
     */
    fun urlOf(path: String, vararg query: Pair<String, Any?>): String {
        val parameters = query.flatMap { (name, value) ->
            when (value) {
                null -> emptyList()
                is Collection<*> -> value.map { name to it }
                else -> listOf(name to value)
            }
        }
        val text =
            if (parameters.isEmpty()) ""
            else
                parameters.joinToString("&", prefix = "?") { (name, value) ->
                    "$name=${value.toString().queryEncoded()}"
                }
        return "$base/${path.trimStart('/')}$text"
    }

    /**
     * The URL of a path the server wrote, with its query: the query is kept as it is, where [urlOf]
     * would encode it again.
     */
    fun serverUrl(pathAndQuery: String): String {
        val path = pathAndQuery.substringBefore('?').replace(SLASHES, "/").trimStart('/')
        val query = if ('?' in pathAndQuery) "?" + pathAndQuery.substringAfter('?') else ""
        return "$base/${path.canonical(PATH_ENCODED)}${query.canonical(QUERY_ENCODED)}"
    }

    /**
     * Sends a request and gives its answer. Throws a [RequestFailure] when there is none, or one
     * with a status that is not 2xx.
     */
    suspend fun request(method: HttpMethod, url: String, json: String? = null): HttpResponse =
        perform(url) {
            this.method = method
            header(HttpHeaders.Accept, ACCEPT)
            header(HttpHeaders.Authorization, authorization.reveal())
            if (json != null) setBody(TextContent(json, JSON_BODY))
        }

    suspend inline fun <reified T> get(path: String, vararg query: Pair<String, Any?>): T =
        request(HttpMethod.Get, urlOf(path, *query)).read()

    suspend inline fun <reified B : Any> post(
        path: String,
        body: B,
        vararg query: Pair<String, Any?>,
    ): HttpResponse = request(HttpMethod.Post, urlOf(path, *query), JSON.encodeToString(body))

    /**
     * The file at [url], which the server gave. [readTimeout]: the longest wait for its next bytes;
     * the whole file has no time limit.
     */
    suspend fun file(url: String, connectTimeout: Duration, readTimeout: Duration): ByteArray =
        perform(url) {
                header(HttpHeaders.Accept, "*/*")
                // A subtitle of the server can also be at an address of another host
                // (MediaStream.IsExternalUrl), which must not get the token.
                if (url.startsWith(urlOf("/")))
                    header(HttpHeaders.Authorization, authorization.reveal())
                timeout {
                    requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                    connectTimeoutMillis = connectTimeout.inWholeMilliseconds
                    socketTimeoutMillis = readTimeout.inWholeMilliseconds
                }
            }
            .bytes()

    /**
     * Opens the server's WebSocket and runs [block] with it. Throws when the connection cannot be
     * opened or is lost; returns when the server closes it.
     */
    suspend fun socket(block: suspend DefaultClientWebSocketSession.() -> Unit) {
        val socketUrl = urlOf("/socket")
        http.webSocket(
            request = {
                url.takeFrom(socketUrl)
                url.protocol = if (url.protocol.isSecure()) URLProtocol.WSS else URLProtocol.WS
                header(HttpHeaders.UserAgent, userAgent)
                header(HttpHeaders.Authorization, authorization.reveal())
            },
            block = block,
        )
    }

    // The exceptions of the HTTP client stop here: their messages hold the address.
    private suspend fun perform(url: String, write: HttpRequestBuilder.() -> Unit): HttpResponse {
        val response =
            try {
                http.request(url) {
                    header(HttpHeaders.UserAgent, userAgent)
                    write(this)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                throw RequestFailure.Unreachable("no answer (${e::class.simpleName})")
            } catch (e: Exception) {
                throw RequestFailure.Unusable("request not sent (${e::class.simpleName})")
            }
        if (!response.status.isSuccess()) throw RequestFailure.Status(response.status.value)
        return response
    }

    private companion object {
        val SLASHES = Regex("/+")

        // What OkHttp, the SDK's HTTP client, encoded in a path and in a query that are already
        // encoded (HttpUrl, 5.5.1).
        const val PATH_ENCODED = " \"<>^`{}|"
        const val QUERY_ENCODED = " \"'<>#"
    }
}

private suspend fun HttpResponse.bytes(): ByteArray =
    try {
        readRawBytes()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw RequestFailure.Unusable("answer not read (${e::class.simpleName})")
    }

/**
 * The answer's JSON as [T], whatever its Content-Type, as the SDK. An answer that is not that JSON
 * is a [RequestFailure.Unusable].
 */
internal suspend inline fun <reified T> HttpResponse.read(): T = read(serializer<T>())

// The exception of the JSON decoder stops here: its message holds a part of the answer.
internal suspend fun <T> HttpResponse.read(type: DeserializationStrategy<T>): T {
    val text = bytes().decodeToString()
    return try {
        JSON.decodeFromString(type, text)
    } catch (e: IllegalArgumentException) {
        throw RequestFailure.Unusable("answer not read (${e::class.simpleName})")
    }
}

/**
 * The Authorization header the server reads (AuthorizationContext, 12.4), written as the SDK's
 * AuthorizationHeaderBuilder.
 */
internal fun authorization(
    clientVersion: String,
    deviceId: String,
    deviceName: String,
    token: Secret?,
): Secret {
    val parameters =
        listOfNotNull(
            "Client" to CLIENT_NAME,
            "Version" to clientVersion,
            "DeviceId" to deviceId,
            "Device" to deviceName,
            token?.let { "Token" to it.reveal() },
        )
    return Secret(
        parameters.joinToString(", ", prefix = "MediaBrowser ") { (name, value) ->
            "$name=\"${value.trim().replace('\n', ' ').pathEncoded()}\""
        },
    )
}

private fun Char.isAsciiLetterOrDigit() = this in 'A'..'Z' || this in 'a'..'z' || this in '0'..'9'

private fun StringBuilder.appendEncoded(byte: Byte) {
    append('%').append((byte.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0'))
}

/**
 * A value of a path or of the Authorization header, as the SDK's encodeURLPart: a space is "+". One
 * UTF-16 unit at a time, as the SDK: a character made of two units, such as an emoji, is not
 * written as itself.
 */
internal fun String.pathEncoded(): String = buildString {
    for (char in this@pathEncoded) {
        when {
            char.isAsciiLetterOrDigit() || char in "-_.~" -> append(char)
            char == ' ' -> append('+')
            else -> char.toString().encodeToByteArray().forEach { appendEncoded(it) }
        }
    }
}

private fun String.percentEncoded(kept: (Char) -> Boolean): String = buildString {
    for (byte in this@percentEncoded.encodeToByteArray()) {
        val char = byte.toInt().toChar()
        if (byte >= 0 && kept(char)) append(char) else appendEncoded(byte)
    }
}

/** A value of a query, as OkHttp's addQueryParameter, which the SDK called. */
private fun String.queryEncoded(): String = percentEncoded {
    it.isAsciiLetterOrDigit() || it in "*-._"
}

/**
 * A part of a URL that is already encoded, as OkHttp wrote it: [encoded] and what is not printable
 * ASCII become %XX, the rest is kept.
 */
internal fun String.canonical(encoded: String): String = percentEncoded {
    it > ' ' && it < '\u007f' && it !in encoded
}
