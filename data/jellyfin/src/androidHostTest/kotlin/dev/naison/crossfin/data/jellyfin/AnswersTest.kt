package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.CreditType
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Date
import dev.naison.crossfin.core.ImageType
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.Secret
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException

/**
 * Ids, dates and values the app does not know, in what the server answers. The JSON is written as
 * server 12.4 writes it.
 */
class AnswersTest {
    private val plain = "0123456789abcdef0123456789abcdef"
    private val dashed = "01234567-89ab-cdef-0123-456789abcdef"

    @Test
    fun anIdIsKeptInLowerCaseWithDashesWhateverItsForm() {
        assertEquals(dashed, plain.toIdOrNull())
        assertEquals(dashed, dashed.toIdOrNull())
        assertEquals(dashed, plain.uppercase().toIdOrNull())
        assertEquals(dashed, dashed.uppercase().toIdOrNull())
        for (text in
            listOf(
                "",
                "abc",
                "not an id",
                plain.drop(1),
                plain + "0",
                " $plain",
                "g" + plain.drop(1),
            )) assertNull(text.toIdOrNull(), text)
        assertEquals(dashed, plain.toId())
        assertFailsWith<RequestFailure.Unusable> { "not an id".toId() }
    }

    @Test
    fun theIdsOfAnAnswerAreReadInTheFormTheAppKeeps() {
        val episode =
            JSON.decodeFromString<BaseItemDto>(
                """{"Name":"E","Id":"${plain.uppercase()}","Type":"Episode","SeriesId":"$plain","SeasonId":"$dashed","ParentThumbItemId":"$plain","ParentThumbImageTag":"t","ParentBackdropItemId":"$plain","ParentBackdropImageTags":["b"],"SeriesPrimaryImageTag":"p","People":[{"Name":"P","Id":"$plain","Type":"GuestStar","PrimaryImageTag":"i"}]}""",
            )
        val item = episode.toItem()
        assertEquals(dashed, item.id)
        assertEquals(dashed, item.showId)
        assertEquals(dashed, item.seasonId)
        assertEquals(dashed, item.thumbImage?.itemId)
        assertEquals(dashed, item.backdropImage?.itemId)
        assertEquals(dashed, episode.showPoster()?.itemId)
        val guest = episode.toEpisode().guestStars.single()
        assertEquals(dashed, guest.personId)
        assertEquals(dashed, guest.image?.itemId)
        val user = JSON.decodeFromString<UserDto>("""{"Name":"One","Id":"$plain"}""")
        assertEquals(dashed, user.id)
        // The server's id is kept as the server writes it, as before.
        val server =
            JSON.decodeFromString<PublicSystemInfo>("""{"Id":"$plain","Version":"12.4.0"}""")
        assertEquals(plain, server.id)
        assertFailsWith<SerializationException> {
            JSON.decodeFromString<BaseItemDto>("""{"Id":"not an id","Type":"Movie"}""")
        }
    }

    @Test
    fun aDateIsReadAsUtcAndNoDateAsNone() {
        val read = "2026-01-02T03:04:05.1230000Z".toInstantOrNull()
        assertEquals(Instant.parse("2026-01-02T03:04:05.123Z"), read)
        assertEquals(
            Instant.parse("2026-01-02T01:04:05Z"),
            "2026-01-02T03:04:05+02:00".toInstantOrNull(),
        )
        // What the server writes for "no date", with and without the Z.
        assertNull("0001-01-01T00:00:00.0000000Z".toInstantOrNull())
        assertNull("0001-01-01T00:00:00".toInstantOrNull())
        // A date without its offset was not read before either.
        assertNull("2026-01-02T03:04:05".toInstantOrNull())
        assertNull("not a date".toInstantOrNull())
        assertNull("".toInstantOrNull())
        // The day and the year are those of UTC, in every zone of the device.
        assertEquals(Date(2026, 1, 1), Instant.parse("2026-01-01T23:30:00Z").toDate())
        assertEquals(Date(1961, 5, 6), Instant.parse("1961-05-06T00:00:00Z").toDate())
        assertEquals(2025, Instant.parse("2025-12-31T23:59:59Z").utcYear())
        assertEquals(2026, Instant.parse("2026-01-01T00:00:00Z").utcYear())
    }

    @Test
    fun theDatesOfAnItem() {
        fun item(end: String, lastPlayed: String) =
            JSON.decodeFromString<BaseItemDto>(
                    """{"Id":"$plain","Type":"Series","EndDate":$end,"UserData":{"PlaybackPositionTicks":0,"PlayCount":1,"IsFavorite":false,"LastPlayedDate":$lastPlayed,"Played":true,"UnplayedItemCount":3,"Key":"k","ItemId":"$plain"}}""",
                )
                .toItem()
        val dated = item("\"2025-12-31T23:00:00.0000000Z\"", "\"2026-01-02T03:04:05.0000000Z\"")
        assertEquals(2025, dated.endYear)
        assertEquals(Instant.parse("2026-01-02T03:04:05Z"), dated.watch.lastPlayed)
        assertTrue(dated.watch.watched)
        assertEquals(3, dated.watch.unwatchedCount)
        val none = item("\"0001-01-01T00:00:00.0000000Z\"", "null")
        assertNull(none.endYear)
        assertNull(none.watch.lastPlayed)
    }

    @Test
    fun aValueTheAppDoesNotKnowFailsNothing() {
        val items =
            JSON.decodeFromString<BaseItemDtoQueryResult>(
                """{"Items":[{"Id":"$plain","Type":"SomethingNew","Name":"New","ImageTags":{"SomethingNew":"t","Primary":"p"},"People":[{"Id":"$plain","Name":"A","Role":"R","Type":"SomethingNew"},{"Id":"$plain","Name":"B","Type":null}],"MediaStreams":[{"Type":"SomethingNew","Index":0,"IsDefault":false,"IsForced":false,"IsExternal":false,"IsTextSubtitleStream":false},{"Type":"Video","Index":1,"VideoRangeType":"SomethingNew","VideoRange":"SomethingNew","Width":1920,"Height":1080,"IsDefault":true,"IsForced":false,"IsExternal":false,"IsTextSubtitleStream":false}]},{"Id":"$plain","Type":"Movie","Name":"Film"}],"TotalRecordCount":2,"StartIndex":0}""",
            )
        val (new, film) = items.items
        assertEquals(ItemKind.Other, new.toItem().kind)
        assertEquals(ItemKind.Film, film.toItem().kind)
        assertEquals(ImageType.Primary, new.primaryImage()?.type)
        val (a, b) = new.people.orEmpty().map { it.toCredit() }
        assertEquals(CreditType.Other, a.type)
        // Only an actor and a guest star have a character.
        assertNull(a.character)
        assertEquals(CreditType.Other, b.type)
        val facts = checkNotNull(new.mediaStreams.orEmpty().toMediaFacts(defaultAudioIndex = null))
        assertEquals(1920, facts.width)
        assertNull(facts.hdr)
    }

    private var answer: (FakeServer.Request) -> Pair<Int, String> = { 200 to "{}" }
    private val server = FakeServer { answer(it) }
    private val data = signedInData(server.address)

    @AfterTest
    fun stop() {
        runBlocking { data.connection.signOut() }
        server.stop()
    }

    @Test
    fun aLibraryOfAKindTheAppDoesNotKnowIsLeftOut() = runBlocking {
        answer = {
            200 to
                """{"Items":[{"Name":"Films","Id":"$plain","Type":"CollectionFolder","CollectionType":"movies"},{"Name":"Shows","Id":"$plain","Type":"CollectionFolder","CollectionType":"tvshows"},{"Name":"Mixed","Id":"$plain","Type":"CollectionFolder"},{"Name":"Music","Id":"$plain","Type":"CollectionFolder","CollectionType":"music"},{"Name":"New","Id":"$plain","Type":"CollectionFolder","CollectionType":"somethingnew"}],"TotalRecordCount":5,"StartIndex":0}"""
        }
        val libraries = (data.home.libraries() as Outcome.Success).value
        assertEquals(
            listOf(
                "Films" to LibraryKind.Films,
                "Shows" to LibraryKind.Shows,
                "Mixed" to LibraryKind.Mixed,
            ),
            libraries.map { it.name to it.kind },
        )
        assertEquals(dashed, libraries.first().id)
    }

    private val capabilities =
        PlayerCapabilities(
            setOf("mkv"),
            setOf("h264"),
            setOf("aac"),
            emptySet(),
            1920,
            1080,
            6,
            20_000_000,
            setOf("srt"),
            emptySet(),
        )

    /**
     * As a refusal the app knows ("NotAllowed"), a playback error it does not know is a failure.
     */
    @Test
    fun aPlaybackErrorTheAppDoesNotKnowIsAFailure() = runBlocking {
        answer = { request ->
            if (request.path.endsWith("/PlaybackInfo"))
                200 to """{"MediaSources":[],"ErrorCode":"SomethingNew"}"""
            else 200 to """{"Items":[],"TotalRecordCount":0,"StartIndex":0}"""
        }
        assertEquals(
            Outcome.Failure(DataError.Unexpected),
            data.playback.prepare(plain, Duration.ZERO, null, null, capabilities),
        )
    }

    /** What `:core` and the saved accounts give is taken in both forms, and sent with dashes. */
    @Test
    fun anIdOfTheAppIsSentWithDashesWhateverItsForm() = runBlocking {
        answer = { 200 to """{"Id":"$plain","Type":"Series","Name":"N"}""" }
        for (id in listOf(plain, dashed, plain.uppercase(), dashed.uppercase())) {
            server.requests.clear()
            data.playback.showCast(id)
            val request = server.requests.single()
            assertEquals("/Items/$dashed", request.path)
            assertEquals("userId=00000000-0000-0000-0000-000000000001", request.query)
        }
        // An account saved by the app holds its user id with dashes.
        val saved = testData()
        saved.connection.signIn(
            StoredAccount("s", "Server", server.address, dashed.uppercase(), "One", Secret("t")),
        )
        assertEquals(dashed, saved.connection.current.value?.userId)
        assertEquals(Outcome.Failure(DataError.Unexpected), data.playback.showCast("not an id"))
    }
}
