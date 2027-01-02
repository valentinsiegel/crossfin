package dev.naison.crossfin.data.jellyfin.server

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.naison.crossfin.core.ConnectResult
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.LibrarySort
import dev.naison.crossfin.core.LibraryView
import dev.naison.crossfin.core.Neighbours
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlayMethod
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.QuickConnectState
import dev.naison.crossfin.core.SearchKind
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.image
import dev.naison.crossfin.data.jellyfin.ItemType
import dev.naison.crossfin.data.jellyfin.JellyfinData
import dev.naison.crossfin.data.jellyfin.episodes
import dev.naison.crossfin.data.jellyfin.items
import dev.naison.crossfin.data.jellyfin.testData
import dev.naison.crossfin.data.jellyfin.toInstantOrNull
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import kotlin.system.exitProcess
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

/**
 * Read-only calls, sign in and sign out against the server given by `crossfin.test.server`,
 * `crossfin.test.user` and `crossfin.test.password` of `local.properties`. A program, not a test:
 * `./gradlew :data:jellyfin:serverTest` runs it and `check` does not. Prints counts and types only:
 * never names, addresses or tokens of that server.
 */
fun main() {
    try {
        with(ServerTest()) {
            browseAndPlay()
            playerData()
            quickConnectGivesACode()
        }
    } catch (failure: Throwable) {
        failure.printStackTrace()
        exitProcess(1)
    }
    // The HTTP client keeps threads that would hold the program open.
    exitProcess(0)
}

class ServerTest {
    private val address = setting("CROSSFIN_TEST_SERVER")
    private val user = setting("CROSSFIN_TEST_USER")
    private val password = setting("CROSSFIN_TEST_PASSWORD")

    /** The build script gives each `crossfin.test.*` line of `local.properties` under this name. */
    private fun setting(name: String): String =
        System.getenv(name)
            ?: fail("${name.lowercase().replace('_', '.')} is missing in local.properties")

    /** Fails without printing the value, which may hold server data. */
    private fun <T> Outcome<T>.ok(what: String): T =
        when (this) {
            is Outcome.Success -> value
            is Outcome.Failure -> fail("$what: $error")
        }

    /**
     * Kept under build/ so the device id, and so the server's device entry, stays the same across
     * runs.
     */
    private fun testJellyfinData(name: String): JellyfinData {
        val file = File("build/test-datastore/$name.preferences_pb")
        return testData(PreferenceDataStoreFactory.create { file })
    }

    /** Fails without printing the two values, which hold server data. */
    private fun assertSame(expected: Any?, actual: Any?, what: String) =
        assertTrue(expected == actual, what)

    fun browseAndPlay() = runBlocking {
        val data = testJellyfinData("server-test")

        val server =
            when (val found = data.accounts.connect(address)) {
                is ConnectResult.Found -> found.server
                is ConnectResult.NotFound ->
                    fail("connect: not found, ${found.triedAddresses.size} addresses tried")
            }
        println("public users: ${data.accounts.publicUsers(server).ok("publicUsers").size}")
        println(
            "quick connect enabled: ${data.accounts.isQuickConnectEnabled(server).ok("quickConnectEnabled")}",
        )

        val account = data.accounts.signIn(server, user, Secret(password)).ok("signIn")
        try {
            assertSame(account, data.accounts.currentAccount.value, "current account")
            assertSame(account, data.accounts.lastAccount(), "last account")
            data.accounts.open(account).ok("open")
            browse(data)
        } finally {
            data.accounts.signOut().ok("signOut")
        }
        assertTrue(data.accounts.currentAccount.value == null, "an account is left")
        assertTrue(data.accounts.savedAccounts.first().isEmpty(), "a saved account is left")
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
        assertSame(dates.sortedDescending(), dates, "entries in progress, latest first")
        assertEquals(
            continueWatching.size,
            continueWatching.distinctBy { it.showId ?: it.id }.size,
        )
        val rows =
            listOf(
                "latest films" to data.home.latestFilms().ok("latestFilms"),
                "latest shows" to data.home.latestShows().ok("latestShows"),
                "recently added" to data.home.recentlyAdded().ok("recentlyAdded"),
            )
        rows.forEach { (name, latest) ->
            println(
                "$name: ${latest.groupingBy { it.kind }.eachCount()}, posters ${latest.count { it.primaryImage != null }}/${latest.size}",
            )
            // Episode and Season entries are drawn as their show, with its count of episodes left.
            val drawnAsShow = latest.filter {
                it.kind == ItemKind.Episode || it.kind == ItemKind.Season
            }
            if (drawnAsShow.isNotEmpty()) {
                println(
                    "  as show: ${drawnAsShow.size}, with episodes left ${drawnAsShow.count { it.watch.unwatchedCount != null }}",
                )
                assertTrue(drawnAsShow.all { it.watch.unwatchedCount != null })
            }
        }

        checkFeatured(data, libraries)

        for (kind in SearchKind.entries) {
            val results = data.search.search("the", kind, limit = 10).ok("search $kind")
            println("search $kind: ${results.items.size} items, total ${results.totalCount}")
        }

        val films = libraries.firstOrNull { it.kind == LibraryKind.Films }
        if (films == null) return println("no film library: the rest is not checked")
        val page = data.library.items(films, LibraryView(), startIndex = 0, limit = 20).ok("items")
        checkLetterIndex(data, films, LibraryView(), page.totalCount)
        libraries.forEach { checkSortAndFilters(data, it) }

        val filmItem =
            page.items.firstOrNull { it.kind == ItemKind.Film }
                ?: return println("no film: the rest is not checked")
        val film = data.details.film(filmItem.id).ok("film")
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

        val image =
            film.primaryImage
                ?: film.backdropImage
                ?: return println("first film has no image: the rest is not checked")
        // Image GET without any authentication.
        val connection =
            URI(checkNotNull(data.images.url(image, 300, 450))).toURL().openConnection()
                as HttpURLConnection
        connection.requestMethod = "HEAD"
        println("image without token: HTTP ${connection.responseCode}")
        assertEquals(200, connection.responseCode)

        val shows =
            libraries.firstOrNull { it.kind == LibraryKind.Shows }
                ?: return println("no show library: the rest is not checked")
        val showItem =
            data.library.items(shows, LibraryView(), 0, 1).ok("show items").items.firstOrNull()
                ?: return println("empty show library: the rest is not checked")
        val show = data.details.show(showItem.id).ok("show")
        val start =
            show.startEpisode ?: return println("show without episode: the rest is not checked")
        val episodes = data.details.episodes(show.id, checkNotNull(start.seasonId)).ok("episodes")
        assertTrue(episodes.any { it.id == start.id })
        println(
            "show: ${show.seasons.size} seasons, cast ${show.cast.size}, start episode season ${episodes.size} episodes, guests ${episodes.sumOf { it.guestStars.size }}",
        )

        val personId =
            (film.cast + show.cast).firstOrNull()?.personId
                ?: return println("no cast: the person is not checked")
        val person = data.details.person(personId).ok("person")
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
        val now = Clock.System.now()
        // The server's dates are UTC.
        fun Instant.toLocalDate() = toLocalDateTime(TimeZone.UTC).date
        for (library in libraries) {
            val page =
                signed.api
                    .items(
                        userId = signed.userId,
                        parentId = library.id,
                        recursive = true,
                        includeItemTypes = listOf(ItemType.FILM, ItemType.SHOW),
                        sortBy = listOf("PremiereDate"),
                        sortOrder = listOf("Descending"),
                        limit = 50,
                    )
                    .items
            val slide = featured.firstOrNull { slide -> page.any { it.id == slide.item.id } }
            if (page.isEmpty()) continue
            assertTrue(slide != null, "a ${library.kind} library has no slide")
            val expectedKind =
                when (library.kind) {
                    LibraryKind.Films -> setOf(ItemKind.Film)
                    LibraryKind.Shows -> setOf(ItemKind.Show)
                    LibraryKind.Mixed -> setOf(ItemKind.Film, ItemKind.Show)
                }
            assertTrue(slide.item.kind in expectedKind)
            // The server's key (12.4 OrderMapper): the release date, else 1 January of the
            // production year.
            val keys = page.map {
                it.premiereDate?.toInstantOrNull()
                    ?: it.productionYear?.let { year ->
                        LocalDate(year, 1, 1).atStartOfDayIn(TimeZone.UTC)
                    }
            }
            val dated = keys.filterNotNull()
            // Undated items never come before dated ones, keys go down, and the slide holds the
            // maximum.
            assertSame(dated, keys.take(dated.size), "dated items first")
            assertSame(
                dated.map { it.toLocalDate() }.sortedDescending(),
                dated.map { it.toLocalDate() },
                "latest release first",
            )
            assertSame(
                dated.firstOrNull()?.toLocalDate(),
                keys[page.indexOfFirst { it.id == slide.item.id }]?.toLocalDate(),
                "the slide has the latest release date",
            )
            val yearOnly = page.count {
                it.premiereDate?.toInstantOrNull() == null && it.productionYear != null
            }
            println(
                "a ${library.kind} library: page ${page.size}, year only $yearOnly, undated ${page.size - dated.size}, in the future ${dated.count { it > now }}",
            )
        }
    }

    /** The letter starts of the rail are those [indexOfLetter] gives. */
    private suspend fun checkLetterIndex(
        data: JellyfinData,
        library: Library,
        view: LibraryView,
        total: Int,
    ) {
        assertEquals(0, data.library.indexOfLetter(library, view, '#').ok("indexOfLetter #"))
        val atM = data.library.indexOfLetter(library, view, 'M').ok("indexOfLetter M")
        println("${library.kind} library: $total items, first at M = $atM")
        val starts =
            data.library.letterStarts(library, view).ok("letterStarts").associateBy { it.letter }
        for (letter in listOf('A', 'M', 'S', 'Z')) {
            assertEquals(
                data.library.indexOfLetter(library, view, letter).ok("indexOfLetter $letter"),
                starts.getValue(letter).index,
            )
        }
        println("letters with titles: ${starts.values.count { it.hasTitles }} of ${starts.size}")
    }

    /**
     * Every sort gives every title; each genre and decade gives some, and several give at least as
     * many as one; watched and not watched share the titles; the letters follow the filters.
     */
    private suspend fun checkSortAndFilters(data: JellyfinData, library: Library) {
        suspend fun count(view: LibraryView) =
            data.library.items(library, view, 0, 1).ok("items of $view").totalCount
        val all = count(LibraryView())
        for (sort in LibrarySort.entries) assertEquals(all, count(LibraryView(sort)))
        val watched = count(LibraryView(watched = true))
        val notWatched = count(LibraryView(watched = false))
        assertEquals(all, watched + notWatched)
        val filters = data.library.filters(library).ok("filters")
        val genres = filters.genres.map { count(LibraryView(genres = setOf(it))) }
        val decades = filters.decades.map { count(LibraryView(decades = setOf(it))) }
        println(
            "${library.kind} library: $all titles, $watched watched, genres $genres, decades $decades",
        )
        assertTrue((genres + decades).all { it in 1..all })
        // A title has one first year at most.
        assertEquals(decades.sum(), count(LibraryView(decades = filters.decades.toSet())))
        val two = LibraryView(genres = filters.genres.take(2).toSet())
        val ofTwo = count(two)
        assertTrue(ofTwo in genres.take(2).let { (it.maxOrNull() ?: 0)..it.sum() })
        checkLetterIndex(data, library, two, ofTwo)
    }

    /**
     * Data of the player. Read-only: PlaybackInfo is asked, no stream is opened, nothing is
     * reported or marked.
     */
    fun playerData() = runBlocking {
        // DataStore allows one instance per file in a process: not the file of browseAndPlay.
        val data = testJellyfinData("player-test")
        val server =
            (data.accounts.connect(address) as? ConnectResult.Found)?.server ?: fail("connect")
        data.accounts.signIn(server, user, Secret(password)).ok("signIn")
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
            signed.api
                .items(
                    userId = signed.userId,
                    recursive = true,
                    includeItemTypes = listOf(ItemType.FILM),
                    fields = listOf("Chapters", "Trickplay"),
                    limit = 200,
                )
                .items
        println(
            "films read: ${films.size}, with chapters ${films.count { !it.chapters.isNullOrEmpty() }}, with trickplay ${films.count { !it.trickplay.isNullOrEmpty() }}",
        )

        val withChapters = films.firstOrNull { !it.chapters.isNullOrEmpty() }
        if (withChapters != null) {
            val item = data.playback.playerItem(withChapters.id).ok("playerItem chapters")
            assertEquals(withChapters.chapters.orEmpty().size, item.chapters.size)
            assertSame(item.chapters.sortedBy { it.start }, item.chapters, "chapters in order")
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
            val item = data.playback.playerItem(withTrickplay.id).ok("playerItem trickplay")
            assertTrue(item.trickplay.isNotEmpty(), "trickplay of the item's own file")
            for (t in item.trickplay) {
                println(
                    "trickplay: ${t.width}x${t.height}, sheet ${t.columns}x${t.rows}, ${t.count} pictures every ${t.interval}, ${t.sheetUrls.size} sheets",
                )
            }
            val trickplay = item.trickplay.first()
            val last = trickplay.image(trickplay.count - 1)
            val sheet = URI(last.url).toURL().openConnection() as HttpURLConnection
            sheet.setRequestProperty("Authorization", trickplay.authorization.reveal())
            val image = javax.imageio.ImageIO.read(sheet.inputStream)
            println(
                "last sheet: HTTP ${sheet.responseCode}, ${sheet.contentType}, ${image.width}x${image.height}, last picture at ${last.x},${last.y}",
            )
            assertEquals(200, sheet.responseCode)
            assertTrue(
                last.x + trickplay.width <= image.width &&
                    last.y + trickplay.height <= image.height,
            )
            sheet.disconnect()
            val withoutToken = URI(last.url).toURL().openConnection() as HttpURLConnection
            println("sheet without token: HTTP ${withoutToken.responseCode}")
            assertEquals(401, withoutToken.responseCode)
            withoutToken.disconnect()
        } else println("no film with trickplay")

        val film = films.firstOrNull() ?: return println("no film")
        val item = data.playback.playerItem(film.id).ok("playerItem film")
        assertSame(
            Neighbours(null, null),
            data.playback.neighbours(item.item).ok("neighbours film"),
            "a film has no neighbour",
        )
        println(
            "film: segments ${item.segments.groupingBy { it.kind }.eachCount()}, year ${item.item.year != null}",
        )

        val full =
            data.playback
                .prepare(film.id, Duration.ZERO, null, null, shieldLikeCapabilities)
                .ok("prepare")
        val source = full.source
        println(
            "source: container ${source.container}, size ${source.size != null}, bitrate ${source.bitrate}, video ${source.video?.codec} ${source.video?.profile} level ${source.video?.level} ${source.video?.bitrate} ${source.video?.frameRate} fps, ${source.video?.bitDepth} bit ${source.video?.pixelFormat} hdr ${source.video?.hdr} ${source.video?.colorSpace}/${source.video?.colorPrimaries}/${source.video?.colorTransfer}",
        )
        println(
            "audio: ${full.audioTracks.map { "${it.codec} ${it.channels} ch ${it.bitrate} ${it.sampleRate} Hz" }}",
        )
        checkStream(full)
        checkServerChoice(data, films.map { it.id })
        val sourceBitrate = checkNotNull(source.bitrate)
        val limit = 1_500_000
        if (sourceBitrate <= limit) return println("source bitrate under the limit: not checked")
        val limited =
            data.playback
                .prepare(
                    film.id,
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
        checkStream(limited)
        assertTrue(videoBitrate != null && videoBitrate <= limit)
    }

    /** The stream's URL holds no token and answers to the plan's Authorization header. */
    private fun checkStream(plan: PlaybackPlan) {
        assertFalse(Regex("(?i)api_?key").containsMatchIn(plan.url), "token in the stream URL")
        val stream = URI(plan.url).toURL().openConnection() as HttpURLConnection
        stream.setRequestProperty("Authorization", plan.authorization.reveal())
        stream.setRequestProperty("Range", "bytes=0-0")
        println("stream ${plan.method} with the header: HTTP ${stream.responseCode}")
        assertTrue(stream.responseCode in 200..299)
        stream.disconnect()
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
            signed.api
                .items(
                    userId = signed.userId,
                    recursive = true,
                    includeItemTypes = listOf(ItemType.SHOW),
                    limit = 30,
                )
                .items
        for (show in shows) {
            val episodes = signed.api.episodes(show.id, signed.userId, isMissing = false).items
            // Second episode of the second season present: its first is a season border.
            val seasons = episodes.mapNotNull { it.seasonId }.distinct()
            if (seasons.size < 2 || episodes.size < 4) continue
            val border = episodes.indexOfFirst { it.seasonId == seasons[1] }
            for (at in
                listOf(border, border + 1, 0, episodes.lastIndex)
                    .filter { it in episodes.indices }
                    .distinct()) {
                val item = data.playback.playerItem(episodes[at].id).ok("playerItem episode")
                val around = data.playback.neighbours(item.item).ok("neighbours")
                assertSame(episodes.getOrNull(at - 1)?.id, around.previous?.id, "previous episode")
                assertSame(episodes.getOrNull(at + 1)?.id, around.next?.id, "next episode")
                assertTrue(item.item.showName != null && item.item.episodeNumber != null)
            }
            val specials = episodes.count { it.parentIndexNumber == 0 }
            println(
                "neighbours: show with ${seasons.size} seasons, ${episodes.size} episodes, $specials specials; border, middle, first and last checked",
            )
            return
        }
        println("no show with two seasons")
    }

    fun quickConnectGivesACode() = runBlocking {
        val data = testJellyfinData("quick-connect-test")
        val server =
            (data.accounts.connect(address) as? ConnectResult.Found)?.server ?: fail("connect")
        if (!data.accounts.isQuickConnectEnabled(server).ok("enabled")) {
            return@runBlocking println("quick connect is off on the test server: not checked")
        }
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
