package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.ConnectResult
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.Neighbours
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlayMethod
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.QuickConnectState
import dev.naison.crossfin.core.SearchKind
import dev.naison.crossfin.core.picture
import java.net.HttpURLConnection
import java.net.URI
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.serializer.toUUID
import org.junit.Assume.assumeTrue

/**
 * Read-only calls, sign in and sign out against the server given by CROSSFIN_TEST_* (skipped
 * without them). Prints counts and types only: never names, addresses or tokens of that server.
 */
class ServerTest {
    init {
        useAndroidLog()
    }

    private val address: String? = System.getenv("CROSSFIN_TEST_SERVER")
    private val user: String? = System.getenv("CROSSFIN_TEST_USER")
    private val password: String? = System.getenv("CROSSFIN_TEST_PASSWORD")

    /** Fails without printing the value, which may hold server data. */
    private fun <T> Outcome<T>.ok(what: String): T =
        when (this) {
            is Outcome.Success -> value
            is Outcome.Failure -> fail("$what: $error")
        }

    @Test
    fun browseAndPlay() = runBlocking {
        assumeTrue(address != null && user != null && password != null)
        val data = testJellyfinData("server-test")

        val server =
            when (val found = data.accounts.connect(address!!)) {
                is ConnectResult.Found -> found.server
                is ConnectResult.NotFound ->
                    fail("connect: not found, ${found.triedAddresses.size} addresses tried")
            }
        println("public users: ${data.accounts.publicUsers(server).ok("publicUsers").size}")
        println(
            "quick connect enabled: ${data.accounts.isQuickConnectEnabled(server).ok("quickConnectEnabled")}",
        )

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
        println(
            "continue watching: ${continueWatching.size} entries, ${inProgress.size} in progress",
        )
        // Entries in progress carry their own play date, so their relative order is checkable.
        val dates = inProgress.mapNotNull { it.watch.lastPlayed }
        assertEquals(dates.sortedDescending(), dates)
        assertEquals(
            continueWatching.size,
            continueWatching.distinctBy { it.seriesId ?: it.id }.size,
        )
        libraries.forEach { library ->
            val latest = data.home.latest(library.id).ok("latest")
            println(
                "latest in a ${library.kind} library: ${latest.groupingBy { it.kind }.eachCount()}, posters ${latest.count { it.primaryImage != null }}/${latest.size}",
            )
            // Episode and Season entries are drawn as their show, with its count of episodes left.
            val drawnAsShow = latest.filter {
                it.kind == ItemKind.Episode || it.kind == ItemKind.Season
            }
            if (drawnAsShow.isNotEmpty()) {
                println(
                    "  as show: ${drawnAsShow.size}, with episodes left ${drawnAsShow.count { it.watch.unplayedCount != null }}",
                )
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
        println(
            "film: media facts ${film.media != null}, hdr ${film.media?.hdr}, directors ${film.directors.size}, cast ${film.cast.size}",
        )

        val plan =
            data.playback
                .prepare(film.id, Duration.ZERO, null, null, shieldLikeCapabilities)
                .ok("prepare")
        println(
            "playback: method ${plan.method}, transcoded ${plan.isTranscoded}, container ${plan.container}, audio ${plan.audioTracks.size}, subtitles ${plan.subtitleTracks.groupingBy { it.delivery }.eachCount()}",
        )

        val image = film.primaryImage ?: film.backdropImage
        assumeTrue("first film has no image", image != null)
        // Image GET without any authentication.
        val connection =
            URI(checkNotNull(data.images.url(image!!, 300, 450))).toURL().openConnection()
                as HttpURLConnection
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
        println(
            "show: ${show.seasons.size} seasons, cast ${show.cast.size}, start episode season ${episodes.size} episodes, guests ${episodes.sumOf { it.guestStars.size }}",
        )

        val personId = (film.cast + show.cast).firstOrNull()?.personId
        assumeTrue("no cast", personId != null)
        val person = data.details.person(personId!!).ok("person")
        println(
            "person: ${person.films.size} films, ${person.shows.size} shows, ${person.episodes.size} episodes, birth date ${person.birthDate != null}",
        )
    }

    /**
     * Each slide is of its library's kind and has the most recent release date of a page sorted the
     * same way.
     */
    private suspend fun checkFeatured(data: JellyfinData, libraries: List<Library>) {
        val featured = data.home.featured(libraries).ok("featured")
        val logos = featured.mapNotNull { it.logo }
        println("featured logos: ${logos.size} of ${featured.size}")
        for (logo in logos) {
            val url = checkNotNull(data.images.url(logo, 720, 160))
            // Without Accept the server answers PNG for a transparent original; with WebP accepted,
            // WebP.
            for (accept in listOf(null, "image/webp,image/*")) {
                val request = URI(url).toURL().openConnection() as HttpURLConnection
                accept?.let { request.setRequestProperty("Accept", it) }
                val type = request.contentType
                println("logo with Accept=${accept != null}: HTTP ${request.responseCode}, $type")
                assertEquals(200, request.responseCode)
                assertTrue(type in setOf("image/png", "image/webp", "image/gif"), "type $type")
                if (type == "image/png") {
                    // PNG header: byte 25 is the colour type; 4 and 6 have an alpha channel.
                    val colourType = request.inputStream.use { it.readNBytes(26) }[25].toInt()
                    println("  png colour type $colourType")
                }
                request.disconnect()
            }
        }
        println(
            "featured: ${featured.size} slides for ${libraries.size} libraries, kinds ${featured.map { it.item.kind }}, with overview ${featured.count { it.overview != null }}, with backdrop ${featured.count { it.item.backdropImage != null }}",
        )
        val signed = checkNotNull(data.connection.current.value)
        val now = java.time.LocalDateTime.now()
        for (library in libraries) {
            val page =
                signed.api.libraryApi
                    .getItems(
                        userId = signed.userId,
                        parentId = library.id.toUUID(),
                        recursive = true,
                        includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
                        sortBy = listOf(ItemSortBy.PREMIERE_DATE),
                        sortOrder = listOf(SortOrder.DESCENDING),
                        limit = 50,
                    )
                    .content
                    .items
            val slide = featured.firstOrNull { slide ->
                page.any { it.id.toString() == slide.item.id }
            }
            if (page.isEmpty()) continue
            assertTrue(slide != null, "a ${library.kind} library has no slide")
            val expectedKind =
                when (library.kind) {
                    LibraryKind.Movies -> setOf(ItemKind.Movie)
                    LibraryKind.Shows -> setOf(ItemKind.Series)
                    LibraryKind.Mixed -> setOf(ItemKind.Movie, ItemKind.Series)
                }
            assertTrue(slide.item.kind in expectedKind)
            // The server's key (12.4 OrderMapper): the release date, else 1 January of the
            // production year.
            val keys = page.map {
                it.premiereDate
                    ?: it.productionYear?.let { year ->
                        java.time.LocalDateTime.of(year, 1, 1, 0, 0)
                    }
            }
            val dated = keys.filterNotNull()
            // Undated items never come before dated ones, keys go down, and the slide holds the
            // maximum.
            assertEquals(dated, keys.take(dated.size))
            assertEquals(
                dated.map { it.toLocalDate() }.sortedDescending(),
                dated.map { it.toLocalDate() },
            )
            assertEquals(
                dated.firstOrNull()?.toLocalDate(),
                keys[page.indexOfFirst { it.id.toString() == slide.item.id }]?.toLocalDate(),
            )
            val yearOnly = page.count { it.premiereDate == null && it.productionYear != null }
            println(
                "a ${library.kind} library: page ${page.size}, year only $yearOnly, undated ${page.size - dated.size}, in the future ${dated.count { it > now }}",
            )
        }
    }

    /** The letter starts of the rail are those [indexOfLetter] gives. */
    private suspend fun checkLetterIndex(data: JellyfinData, libraryId: String, total: Int) {
        assertEquals(0, data.library.indexOfLetter(libraryId, '#').ok("indexOfLetter #"))
        val atM = data.library.indexOfLetter(libraryId, 'M').ok("indexOfLetter M")
        println("film library: $total items, first at M = $atM")
        val starts =
            data.library.letterStarts(libraryId).ok("letterStarts").associateBy { it.letter }
        for (letter in listOf('A', 'M', 'S', 'Z')) {
            assertEquals(
                data.library.indexOfLetter(libraryId, letter).ok("indexOfLetter $letter"),
                starts.getValue(letter).index,
            )
        }
        println("letters with titles: ${starts.values.count { it.hasTitles }} of ${starts.size}")
    }

    /**
     * Data of the player. Read-only: PlaybackInfo is asked, no stream is opened, nothing is
     * reported or marked.
     */
    @Test
    fun playerData() = runBlocking {
        assumeTrue(address != null && user != null && password != null)
        // DataStore allows one instance per file in a process: not the file of browseAndPlay.
        val data = testJellyfinData("player-test")
        val server =
            (data.accounts.connect(address!!) as? ConnectResult.Found)?.server ?: fail("connect")
        data.accounts.signIn(server, user!!, password!!).ok("signIn")
        try {
            checkFilms(data)
            checkNeighbours(data)
        } finally {
            data.accounts.signOut().ok("signOut")
        }
    }

    private suspend fun checkFilms(data: JellyfinData) {
        val signed = checkNotNull(data.connection.current.value)
        val films =
            signed.api.libraryApi
                .getItems(
                    userId = signed.userId,
                    recursive = true,
                    includeItemTypes = listOf(BaseItemKind.MOVIE),
                    fields = listOf(ItemFields.CHAPTERS, ItemFields.TRICKPLAY),
                    limit = 200,
                )
                .content
                .items
        println(
            "films read: ${films.size}, with chapters ${films.count { !it.chapters.isNullOrEmpty() }}, with trickplay ${films.count { !it.trickplay.isNullOrEmpty() }}",
        )

        val withChapters = films.firstOrNull { !it.chapters.isNullOrEmpty() }
        if (withChapters != null) {
            val item =
                data.playback.playerItem(withChapters.id.toString()).ok("playerItem chapters")
            assertEquals(withChapters.chapters!!.size, item.chapters.size)
            assertEquals(item.chapters.sortedBy { it.start }, item.chapters)
            println(
                "chapters: ${item.chapters.size}, named ${item.chapters.count { it.name != null }}, with picture ${item.chapters.count { it.image != null }}",
            )
            item.chapters
                .firstNotNullOfOrNull { it.image }
                ?.let { image ->
                    val request =
                        URI(checkNotNull(data.images.url(image, 256, 144))).toURL().openConnection()
                            as HttpURLConnection
                    println(
                        "chapter picture without token: HTTP ${request.responseCode}, ${request.contentType}",
                    )
                    assertEquals(200, request.responseCode)
                    request.disconnect()
                }
        } else println("no film with chapters")

        val withTrickplay = films.firstOrNull { !it.trickplay.isNullOrEmpty() }
        if (withTrickplay != null) {
            val item =
                data.playback.playerItem(withTrickplay.id.toString()).ok("playerItem trickplay")
            assertTrue(item.trickplay.isNotEmpty(), "trickplay of the item's own file")
            for (t in item.trickplay) {
                println(
                    "trickplay: ${t.width}x${t.height}, sheet ${t.columns}x${t.rows}, ${t.count} pictures every ${t.interval}, ${t.sheetUrls.size} sheets",
                )
            }
            val trickplay = item.trickplay.first()
            val last = trickplay.picture(trickplay.count - 1)
            val sheet = URI(last.url).toURL().openConnection() as HttpURLConnection
            val picture = javax.imageio.ImageIO.read(sheet.inputStream)
            println(
                "last sheet: HTTP ${sheet.responseCode}, ${sheet.contentType}, ${picture.width}x${picture.height}, last picture at ${last.x},${last.y}",
            )
            assertEquals(200, sheet.responseCode)
            assertTrue(
                last.x + trickplay.width <= picture.width &&
                    last.y + trickplay.height <= picture.height,
            )
            sheet.disconnect()
            val withoutToken =
                URI(last.url.substringBefore('?')).toURL().openConnection() as HttpURLConnection
            println("sheet without token: HTTP ${withoutToken.responseCode}")
            assertEquals(401, withoutToken.responseCode)
            withoutToken.disconnect()
        } else println("no film with trickplay")

        val film = films.firstOrNull() ?: return println("no film")
        val item = data.playback.playerItem(film.id.toString()).ok("playerItem film")
        assertEquals(
            Neighbours(null, null),
            data.playback.neighbours(item.item).ok("neighbours film"),
        )
        println(
            "film: segments ${item.segments.groupingBy { it.kind }.eachCount()}, year ${item.item.year != null}",
        )

        val full =
            data.playback
                .prepare(film.id.toString(), Duration.ZERO, null, null, shieldLikeCapabilities)
                .ok("prepare")
        val source = full.source
        println(
            "source: container ${source.container}, size ${source.size != null}, bitrate ${source.bitrate}, video ${source.video?.codec} ${source.video?.profile} level ${source.video?.level} ${source.video?.bitrate} ${source.video?.frameRate} fps, ${source.video?.bitDepth} bit ${source.video?.pixelFormat} hdr ${source.video?.hdr} ${source.video?.colorSpace}/${source.video?.colorPrimaries}/${source.video?.colorTransfer}",
        )
        println(
            "audio: ${full.audioTracks.map { "${it.codec} ${it.channels} ch ${it.bitrate} ${it.sampleRate} Hz" }}",
        )
        checkServerChoice(data, films.map { it.id.toString() })
        val sourceBitrate = checkNotNull(source.bitrate)
        val limit = 1_500_000
        assumeTrue("source bitrate under the limit", sourceBitrate > limit)
        val limited =
            data.playback
                .prepare(
                    film.id.toString(),
                    Duration.ZERO,
                    null,
                    null,
                    shieldLikeCapabilities.copy(maxBitrate = limit),
                )
                .ok("prepare limited")
        val query =
            URI(limited.url).rawQuery.split('&').associate {
                it.substringBefore('=').lowercase() to it.substringAfter('=')
            }
        val videoBitrate = query["videobitrate"]?.toInt()
        println(
            "limited to $limit: transcoded ${limited.isTranscoded}, video bitrate $videoBitrate, audio bitrate ${query["audiobitrate"]}",
        )
        assertTrue(limited.isTranscoded)
        assertEquals(PlayMethod.Transcode, limited.method)
        assertTrue(videoBitrate != null && videoBitrate <= limit)
    }

    /**
     * On a film with several audio or subtitle tracks, the plan carries the server's own pick for
     * this user.
     */
    private suspend fun checkServerChoice(data: JellyfinData, filmIds: List<String>) {
        for (id in filmIds.take(40)) {
            val plan =
                data.playback
                    .prepare(id, Duration.ZERO, null, null, shieldLikeCapabilities)
                    .ok("prepare")
            if (plan.audioTracks.size < 2 && plan.subtitleTracks.size < 2) continue
            val choice = checkNotNull(plan.serverChoice) { "no server choice" }
            // With no audio asked, PlaybackInfo plays the server's default audio track.
            assertEquals(choice.audioIndex, plan.audioIndex)
            println(
                "server choice: ${plan.audioTracks.size} audio, ${plan.subtitleTracks.size} subtitles (forced ${plan.subtitleTracks.count { it.isForced }}, default ${plan.subtitleTracks.count { it.isDefault }}), audio picked ${choice.audioIndex != null}, subtitles picked ${choice.subtitleIndex != null}",
            )
            return
        }
        println("no film with several tracks in the first 40")
    }

    private suspend fun checkNeighbours(data: JellyfinData) {
        val signed = checkNotNull(data.connection.current.value)
        val shows =
            signed.api.libraryApi
                .getItems(
                    userId = signed.userId,
                    recursive = true,
                    includeItemTypes = listOf(BaseItemKind.SERIES),
                    limit = 30,
                )
                .content
                .items
        for (show in shows) {
            val episodes =
                signed.api.showApi
                    .getEpisodes(show.id, signed.userId, isMissing = false)
                    .content
                    .items
            // Second episode of the second season present: its first is a season border.
            val seasons = episodes.mapNotNull { it.seasonId }.distinct()
            if (seasons.size < 2 || episodes.size < 4) continue
            val border = episodes.indexOfFirst { it.seasonId == seasons[1] }
            for (at in
                listOf(border, border + 1, 0, episodes.lastIndex)
                    .filter { it in episodes.indices }
                    .distinct()) {
                val item =
                    data.playback.playerItem(episodes[at].id.toString()).ok("playerItem episode")
                val around = data.playback.neighbours(item.item).ok("neighbours")
                assertEquals(episodes.getOrNull(at - 1)?.id?.toString(), around.previous?.id)
                assertEquals(episodes.getOrNull(at + 1)?.id?.toString(), around.next?.id)
                assertTrue(item.item.seriesName != null && item.item.episodeNumber != null)
            }
            val specials = episodes.count { it.parentIndexNumber == 0 }
            println(
                "neighbours: show with ${seasons.size} seasons, ${episodes.size} episodes, $specials specials; border, middle, first and last checked",
            )
            return
        }
        println("no show with two seasons")
    }

    @Test
    fun quickConnectGivesACode() = runBlocking {
        assumeTrue(address != null)
        val data = testJellyfinData("quick-connect-test")
        val server =
            (data.accounts.connect(address!!) as? ConnectResult.Found)?.server ?: fail("connect")
        assumeTrue(
            "quick connect is off on the test server",
            data.accounts.isQuickConnectEnabled(server).ok("enabled"),
        )
        val first = data.accounts.quickConnect(server).first()
        assertTrue(
            first is QuickConnectState.Waiting && first.code.length == 6,
            "first state: ${first::class.simpleName}",
        )
    }

    private val shieldLikeCapabilities =
        PlayerCapabilities(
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
