package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.ConnectResult
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.serializer.toUUID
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
    init {
        useAndroidLog()
    }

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
        try {
            assertEquals(account, data.accounts.currentAccount.value)
            assertEquals(account, data.accounts.lastAccount())
            data.accounts.open(account).ok("open")
            browse(data)
        } finally {
            data.accounts.signOut().ok("signOut")
        }
        assertEquals(null, data.accounts.currentAccount.value)
        assertEquals(emptyList(), data.accounts.savedAccounts.first())
    }

    private suspend fun browse(data: JellyfinData) {
        val libraries = data.home.libraries().ok("libraries")
        println("libraries: ${libraries.groupingBy { it.kind }.eachCount()}")
        val continueWatching = data.home.continueWatching().ok("continueWatching")
        val inProgress = continueWatching.filter { it.watch.position > Duration.ZERO }
        println("continue watching: ${continueWatching.size} entries, ${inProgress.size} in progress")
        // Entries in progress carry their own play date, so their relative order is checkable.
        val dates = inProgress.mapNotNull { it.watch.lastPlayed }
        assertEquals(dates.sortedDescending(), dates)
        assertEquals(continueWatching.size, continueWatching.distinctBy { it.seriesId ?: it.id }.size)
        libraries.forEach { library ->
            val latest = data.home.latest(library.id).ok("latest")
            println("latest in a ${library.kind} library: ${latest.groupingBy { it.kind }.eachCount()}, posters ${latest.count { it.primaryImage != null }}/${latest.size}")
            // Episode and Season entries are drawn as their show, with its count of episodes left.
            val drawnAsShow = latest.filter { it.kind == ItemKind.Episode || it.kind == ItemKind.Season }
            if (drawnAsShow.isNotEmpty()) {
                println("  as show: ${drawnAsShow.size}, with episodes left ${drawnAsShow.count { it.watch.unplayedCount != null }}")
                assertTrue(drawnAsShow.all { it.watch.unplayedCount != null })
            }
        }

        checkFeatured(data, libraries)

        for (kind in SearchKind.entries) {
            val results = data.search.search("the", kind, limit = 10).ok("search $kind")
            println("search $kind: ${results.items.size} items, total ${results.totalCount}")
        }

        val films = libraries.firstOrNull { it.kind == LibraryKind.Movies }
        assumeTrue("no film library", films != null)
        val page = data.library.items(films!!.id, startIndex = 0, limit = 20).ok("items")
        checkLetterIndex(data, films.id, page.totalCount)

        val filmItem = page.items.firstOrNull { it.kind == ItemKind.Movie }
        assumeTrue("no film", filmItem != null)
        val film = data.details.film(filmItem!!.id).ok("film")
        println("film: media facts ${film.media != null}, hdr ${film.media?.hdr}, directors ${film.directors.size}, cast ${film.cast.size}")

        val plan = data.playback.prepare(film.id, Duration.ZERO, null, null, shieldLikeCapabilities).ok("prepare")
        println("playback: transcoded ${plan.isTranscoded}, container ${plan.container}, audio ${plan.audioTracks.size}, subtitles ${plan.subtitleTracks.groupingBy { it.delivery }.eachCount()}")

        val image = film.primaryImage ?: film.backdropImage
        assumeTrue("first film has no image", image != null)
        // Image GET without any authentication.
        val connection = URI(checkNotNull(data.images.url(image!!, 300, 450))).toURL().openConnection() as HttpURLConnection
        connection.requestMethod = "HEAD"
        println("image without token: HTTP ${connection.responseCode}")
        assertEquals(200, connection.responseCode)

        val shows = libraries.firstOrNull { it.kind == LibraryKind.Shows }
        assumeTrue("no show library", shows != null)
        val showItem = data.library.items(shows!!.id, 0, 1).ok("show items").items.firstOrNull()
        assumeTrue("empty show library", showItem != null)
        val show = data.details.show(showItem!!.id).ok("show")
        val start = show.startEpisode
        assumeTrue("show without episode", start != null)
        val episodes = data.details.episodes(show.id, checkNotNull(start!!.seasonId)).ok("episodes")
        assertTrue(episodes.any { it.id == start.id })
        println("show: ${show.seasons.size} seasons, cast ${show.cast.size}, start episode season ${episodes.size} episodes, guests ${episodes.sumOf { it.guestStars.size }}")

        val personId = (film.cast + show.cast).firstOrNull()?.personId
        assumeTrue("no cast", personId != null)
        val person = data.details.person(personId!!).ok("person")
        println("person: ${person.films.size} films, ${person.shows.size} shows, ${person.episodes.size} episodes, birth date ${person.birthDate != null}")
    }

    /** Each slide is of its library's kind and has the most recent release date of a page sorted the same way. */
    private suspend fun checkFeatured(data: JellyfinData, libraries: List<Library>) {
        val featured = data.home.featured(libraries).ok("featured")
        println("featured: ${featured.size} slides for ${libraries.size} libraries, kinds ${featured.map { it.item.kind }}, with overview ${featured.count { it.overview != null }}, with backdrop ${featured.count { it.item.backdropImage != null }}")
        val signed = checkNotNull(data.connection.current.value)
        val now = java.time.LocalDateTime.now()
        for (library in libraries) {
            val page = signed.api.libraryApi.getItems(
                userId = signed.userId,
                parentId = library.id.toUUID(),
                recursive = true,
                includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
                sortBy = listOf(ItemSortBy.PREMIERE_DATE),
                sortOrder = listOf(SortOrder.DESCENDING),
                limit = 50,
            ).content.items
            val slide = featured.firstOrNull { slide -> page.any { it.id.toString() == slide.item.id } }
            if (page.isEmpty()) continue
            assertTrue(slide != null, "a ${library.kind} library has no slide")
            val expectedKind = when (library.kind) {
                LibraryKind.Movies -> setOf(ItemKind.Movie)
                LibraryKind.Shows -> setOf(ItemKind.Series)
                LibraryKind.Mixed -> setOf(ItemKind.Movie, ItemKind.Series)
            }
            assertTrue(slide.item.kind in expectedKind)
            // The server's key (12.4 OrderMapper): the release date, else 1 January of the production year.
            val keys = page.map { it.premiereDate ?: it.productionYear?.let { year -> java.time.LocalDateTime.of(year, 1, 1, 0, 0) } }
            val dated = keys.filterNotNull()
            // Undated items never come before dated ones, keys go down, and the slide holds the maximum.
            assertEquals(dated, keys.take(dated.size))
            assertEquals(dated.map { it.toLocalDate() }.sortedDescending(), dated.map { it.toLocalDate() })
            assertEquals(dated.firstOrNull()?.toLocalDate(), keys[page.indexOfFirst { it.id.toString() == slide.item.id }]?.toLocalDate())
            val yearOnly = page.count { it.premiereDate == null && it.productionYear != null }
            println("a ${library.kind} library: page ${page.size}, year only $yearOnly, undated ${page.size - dated.size}, in the future ${dated.count { it > now }}")
        }
    }

    /** The item just before the index of M sorts before "m", the item at it sorts at or after "m". */
    private suspend fun checkLetterIndex(data: JellyfinData, libraryId: String, total: Int) {
        assertEquals(0, data.library.indexOfLetter(libraryId, '#').ok("indexOfLetter #"))
        val atM = data.library.indexOfLetter(libraryId, 'M').ok("indexOfLetter M")
        println("film library: $total items, first at M = $atM")
        assumeTrue("no item on both sides of M", atM in 1 until total)
        val around = data.library.items(libraryId, startIndex = atM - 1, limit = 2).ok("items around M").items
        assertTrue(around[0].sortName.lowercase() < "m", "item before M")
        assertTrue(around[1].sortName.lowercase() >= "m", "item at M")
    }

    @Test
    fun quickConnectGivesACode() = runBlocking {
        assumeTrue(address != null)
        val data = testJellyfinData("quick-connect-test")
        val server = (data.accounts.connect(address!!) as? ConnectResult.Found)?.server ?: fail("connect")
        assumeTrue("quick connect is off on the test server", data.accounts.isQuickConnectEnabled(server).ok("enabled"))
        val first = data.accounts.quickConnect(server).first()
        assertTrue(first is QuickConnectState.Waiting && first.code.length == 6, "first state: ${first::class.simpleName}")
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
