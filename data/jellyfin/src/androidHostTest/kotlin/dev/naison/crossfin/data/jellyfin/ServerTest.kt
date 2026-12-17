package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.ConnectResult
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.QuickConnectState
import dev.naison.crossfin.core.SearchKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import java.net.HttpURLConnection
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Duration

/**
 * Read-only calls, sign in and sign out against the server given by CROSSFIN_TEST_* (skipped without them).
 * Prints counts and types only: never names, addresses or tokens of that server.
 */
class ServerTest {
    private val address: String? = System.getenv("CROSSFIN_TEST_SERVER")
    private val user: String? = System.getenv("CROSSFIN_TEST_USER")
    private val password: String? = System.getenv("CROSSFIN_TEST_PASSWORD")

    /** Fails without printing the value, which may hold server data. */
    private fun <T> Outcome<T>.ok(what: String): T = when (this) {
        is Outcome.Success -> value
        is Outcome.Failure -> fail("$what: $error")
    }

    @Test
    fun browseAndPlay() = runBlocking {
        assumeTrue(address != null && user != null && password != null)
        val data = testJellyfinData("server-test")

        val server = when (val found = data.accounts.connect(address!!)) {
            is ConnectResult.Found -> found.server
            is ConnectResult.NotFound -> fail("connect: not found, ${found.triedAddresses.size} addresses tried")
        }
        println("public users: ${data.accounts.publicUsers(server).ok("publicUsers").size}")
        println("quick connect enabled: ${data.accounts.isQuickConnectEnabled(server).ok("quickConnectEnabled")}")

        val account = data.accounts.signIn(server, user!!, password!!).ok("signIn")
        assertEquals(account, data.accounts.currentAccount.value)
        assertEquals(account, data.accounts.lastAccount())
        data.accounts.open(account).ok("open")

        val libraries = data.home.libraries().ok("libraries")
        println("libraries: ${libraries.groupingBy { it.kind }.eachCount()}")
        println("resume: ${data.home.resume().ok("resume").size}, next up: ${data.home.nextUp().ok("nextUp").size}")
        libraries.forEach { library ->
            val latest = data.home.latest(library.id).ok("latest")
            println("latest in a ${library.kind} library: ${latest.groupingBy { it.kind }.eachCount()}")
        }

        val films = libraries.first { it.kind == LibraryKind.Movies }
        val page = data.library.items(films.id, startIndex = 0, limit = 20).ok("items")
        val atM = data.library.indexOfLetter(films.id, 'M').ok("indexOfLetter")
        println("film library: ${page.totalCount} items, first at M = $atM")
        assertTrue(atM in 0..page.totalCount)
        assertEquals(0, data.library.indexOfLetter(films.id, '#').ok("indexOfLetter #"))

        val film = data.details.film(page.items.first { it.kind == ItemKind.Movie }.id).ok("film")
        println("film: media facts ${film.media != null}, hdr ${film.media?.hdr}, directors ${film.directors.size}, cast ${film.cast.size}")

        val shows = libraries.first { it.kind == LibraryKind.Shows }
        val showItem = data.library.items(shows.id, 0, 1).ok("show items").items.single()
        val show = data.details.show(showItem.id).ok("show")
        val episodes = data.details.episodes(show.id, show.seasons.first().id).ok("episodes")
        println("show: ${show.seasons.size} seasons, cast ${show.cast.size}, start episode ${show.startEpisode != null}, first season ${episodes.size} episodes, guests ${episodes.sumOf { it.guestStars.size }}")

        val personId = (film.cast + show.cast).first().personId
        val person = data.details.person(personId).ok("person")
        println("person: ${person.films.size} films, ${person.shows.size} shows, ${person.episodes.size} episodes, birth date ${person.birthDate != null}")

        for (kind in SearchKind.entries) {
            val results = data.search.search("the", kind, limit = 10).ok("search $kind")
            println("search $kind: ${results.items.size} items, total ${results.totalCount}")
        }

        // Image GET without any authentication.
        val image = checkNotNull(film.primaryImage ?: film.backdropImage)
        val connection = URI(data.images.url(image, 300, 450)).toURL().openConnection() as HttpURLConnection
        connection.requestMethod = "HEAD"
        println("image without token: HTTP ${connection.responseCode}")
        assertEquals(200, connection.responseCode)

        val plan = data.playback.prepare(film.id, Duration.ZERO, null, null, shieldLikeCapabilities).ok("prepare")
        println("playback: transcoded ${plan.isTranscoded}, container ${plan.container}, audio ${plan.audioTracks.size}, subtitles ${plan.subtitleTracks.groupingBy { it.delivery }.eachCount()}")

        data.accounts.signOut().ok("signOut")
        assertEquals(null, data.accounts.currentAccount.value)
        assertEquals(emptyList(), data.accounts.savedAccounts.first())
    }

    @Test
    fun quickConnectGivesACode() = runBlocking {
        assumeTrue(address != null)
        val data = testJellyfinData("quick-connect-test")
        val server = (data.accounts.connect(address!!) as? ConnectResult.Found)?.server ?: fail("connect")
        if (data.accounts.isQuickConnectEnabled(server).ok("enabled")) {
            val first = data.accounts.quickConnect(server).first()
            assertTrue(first is QuickConnectState.Waiting && first.code.length == 6, "first state: ${first::class.simpleName}")
        } else {
            println("quick connect is off on the test server")
        }
    }

    private val shieldLikeCapabilities = PlayerCapabilities(
        containers = setOf("mkv", "mp4", "mov", "webm", "ts"),
        videoCodecs = setOf("h264", "hevc", "vp9"),
        audioCodecs = setOf("aac", "ac3", "eac3", "mp3", "opus", "flac"),
        hdrFormats = emptySet(),
        maxWidth = 3840,
        maxHeight = 2160,
        maxAudioChannels = 6,
        maxBitrate = 120_000_000,
        externalSubtitleFormats = setOf("srt", "subrip", "vtt", "webvtt", "ass", "ssa"),
        embeddedSubtitleFormats = setOf("pgssub", "dvdsub"),
    )
}
