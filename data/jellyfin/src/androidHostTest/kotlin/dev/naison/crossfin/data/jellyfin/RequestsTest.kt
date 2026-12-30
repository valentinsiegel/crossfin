package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.VideoDecoder
import io.ktor.http.HttpMethod
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZoneContext

/**
 * The requests the app writes are those of the Jellyfin SDK it used before (1.9.4). The expected
 * texts of these tests were printed by the SDK before it was taken out.
 */
class RequestsTest {
    private val id = "00000000-0000-0000-0000-000000000002"

    @Test
    fun authorizationHeader() {
        fun device(name: String) =
            authorization("1.0 beta", "id", name, Secret("tok en"))
                .reveal()
                .substringAfter("Device=")
        assertEquals(
            "MediaBrowser Client=\"Crossfin\", Version=\"1.0+beta\", DeviceId=\"id\", " +
                "Device=\"Shield\", Token=\"tok+en\"",
            authorization("1.0 beta", "id", "Shield", Secret("tok en")).reveal(),
        )
        assertEquals(
            "MediaBrowser Client=\"Crossfin\", Version=\"0.1.92\", DeviceId=\"dev-1\", " +
                "Device=\"Shield\"",
            authorization("0.1.92", "dev-1", "Shield", token = null).reveal(),
        )
        fun written(name: String) = "\"$name\", Token=\"tok+en\""
        assertEquals(written("Living+room+TV"), device("Living room TV"))
        assertEquals(written("T%C3%A9l%C3%A9+du+salon"), device("Télé du salon"))
        assertEquals(written("a%22b"), device("a\"b"))
        assertEquals(written("a%2Cb%3Dc"), device("a,b=c"))
        assertEquals(written("x+y"), device(" x\ny "))
        assertEquals(written("tab"), device("\ttab"))
        assertEquals(written("a%2Bb%25c~d%2Ae%2Ff%3Ag"), device("a+b%c~d*e/f:g"))
        assertEquals(written("%E6%97%A5%E6%9C%AC"), device("日本"))
        assertEquals(written("a%27b%28c%29%21"), device("a'b(c)!"))
        assertEquals(written("a_b-c.d"), device("a_b-c.d"))
        // The SDK wrote a character made of two UTF-16 units as two "?".
        assertEquals(written("%C3%A9%3F%3F"), device("é\uD83D\uDE00"))
    }

    @Test
    fun urlsOfTheAppsOwnPathsAndQueries() {
        fun url(address: String) =
            testApi(address)
                .urlOf(
                    "/Items/${"a b/c".pathEncoded()}/Images/${"Pri~mary".pathEncoded()}",
                    "n" to null,
                    "s" to "a b+c&d=e/f:g,h|i~j*k'l%m é",
                    "l" to listOf("x", 1, true),
                    "e" to emptyList<String>(),
                    "f" to 1.5,
                )
        val rest =
            "/Items/a+b%2Fc/Images/Pri~mary" +
                "?s=a%20b%2Bc%26d%3De%2Ff%3Ag%2Ch%7Ci%7Ej*k%27l%25m%20%C3%A9&l=x&l=1&l=true&f=1.5"
        assertEquals("http://server:8096$rest", url("http://server:8096"))
        assertEquals("http://server:8096$rest", url("http://server:8096/"))
        assertEquals("https://example.com/jf$rest", url("https://example.com/jf/"))
        assertEquals("http://server:8096$rest", url("http://server:8096?x=1"))
        assertEquals("http://u:p@server:8096/x$rest", url("http://u:p@server:8096/x"))
        val api = testApi("http://server:8096/jf")
        assertEquals("http://server:8096/jf/", api.urlOf("/"))
        assertEquals("http://server:8096/jf/socket", api.urlOf("/socket"))
    }

    @Test
    fun urlsOfThePathsTheServerWrites() {
        for (address in listOf("http://server:8096", "https://example.com/jf/")) {
            val api = testApi(address)
            val base = address.trimEnd('/')
            assertEquals(
                "$base/videos/1/master.m3u8?DeviceId=d&VideoCodec=hevc,h264&x=a%20b&y=%22q%22" +
                    "&z=%27s%27&w=%3C%3E&v=%C3%A9&u=%41%zz&t=a+b&s=1%23frag",
                api.serverUrl(
                    "/videos/1/master.m3u8?DeviceId=d&VideoCodec=hevc,h264&x=a b&y=\"q\"" +
                        "&z='s'&w=<>&v=é&u=%41%zz&t=a+b&s=1#frag",
                ),
            )
            assertEquals("$base/videos/1/stream.mkv", api.serverUrl("videos//1///stream.mkv"))
            assertEquals(
                "$base/Videos/abc/def/Subtitles/3/0/Stream.srt?ApiKey=x",
                api.serverUrl("/Videos/abc/def/Subtitles/3/0/Stream.srt?ApiKey=x"),
            )
            assertEquals("$base/a%20b/%7Bc%7D/d?e={f}", api.serverUrl("/a b/{c}/d?e={f}"))
            assertEquals("$base/a?", api.serverUrl("/a?"))
            assertEquals("$base/a?b", api.serverUrl("/a?b"))
            assertEquals("$base/a?b=&c", api.serverUrl("/a?b=&c"))
        }
    }

    @Test
    fun urlsGivenToThePlayerAndTheImageLoader() {
        val api = testApi("http://server.invalid:8096/jf")
        val items = "http://server.invalid:8096/jf/Items/$id"
        val videos = "http://server.invalid:8096/jf/Videos/$id"
        assertEquals(
            "$items/Images/Chapter?maxWidth=256&maxHeight=144&tag=ta%20g&imageIndex=4",
            api.itemImageUrl(id, "Chapter", 256, 144, "ta g", 4),
        )
        assertEquals(
            "$items/Images/Primary?maxWidth=300&maxHeight=450&tag=abc",
            api.itemImageUrl(id, "Primary", 300, 450, "abc", imageIndex = null),
        )
        assertEquals(
            "$videos/source+id/Subtitles/3/Stream.srt" +
                "?copyTimestamps=false&addVttTimeMap=false&startPositionTicks=0",
            api.subtitleUrl(id, "source id", 3),
        )
        assertEquals("$videos/Trickplay/320/6.jpg", api.trickplaySheetUrl(id, 320, 6))
        // The SDK wrote its empty map of stream options as "{}".
        val always = "&streamOptions=%7B%7D&enableAudioVbrEncoding=true"
        assertEquals(
            "$videos/stream?container=mkv&static=true&tag=etag&playSessionId=p1" +
                "&mediaSourceId=src$always",
            api.videoStreamUrl(id, "mkv", "src", "p1", "etag"),
        )
        assertEquals(
            "$videos/stream?static=true$always",
            api.videoStreamUrl(id, null, null, null, null),
        )
        assertEquals(
            "$videos/stream?container=mov%2Cmp4%2Cm4a%2C3gp%2C3g2%2Cmj2&static=true$always",
            api.videoStreamUrl(id, "mov,mp4,m4a,3gp,3g2,mj2", null, null, null),
        )
        // The SDK refused this container before any request.
        assertFailsWith<RequestFailure.Unusable> {
            api.videoStreamUrl(id, "mkv mp4", null, null, null)
        }
    }

    /** A date of a query is the time of the device's zone with its offset. */
    @Test
    fun datesOfAQuery() {
        val paris = TimeZoneContext.System.get("Europe/Paris")
        fun date(utc: String) = offsetDateTime(Instant.parse(utc), paris)
        assertEquals("2026-12-29T23:00:00+01:00", date("2026-12-29T22:00:00Z"))
        assertEquals("2026-01-02T03:04:05.12+01:00", date("2026-01-02T02:04:05.120Z"))
        assertEquals("2026-07-02T03:04:05.123456+02:00", date("2026-07-02T01:04:05.123456Z"))
        assertEquals(
            "2026-07-02T03:04:00.000000001+02:00",
            date("2026-07-02T01:04:00.000000001Z"),
        )
        assertEquals(
            "http://s/x?d=2026-12-29T23%3A00%3A00%2B01%3A00",
            testApi("http://s").urlOf("/x", "d" to date("2026-12-29T22:00:00Z")),
        )
    }

    private val capabilities =
        PlayerCapabilities(
            containers = setOf("mkv", "mp4"),
            videoCodecs = setOf("h264", "hevc", "vp9"),
            audioCodecs = setOf("aac", "ac3", "eac3", "dts"),
            hdrFormats = setOf(HdrFormat.Hdr10),
            maxWidth = 3840,
            maxHeight = 2160,
            maxAudioChannels = 8,
            maxBitrate = 120_000_000,
            externalSubtitleFormats = setOf("srt", "vtt"),
            embeddedSubtitleFormats = setOf("pgssub"),
            videoDecoders =
                mapOf(
                    "hevc" to
                        VideoDecoder(
                            setOf("main", "main 10"),
                            mapOf("main" to 153, "main 10" to 150),
                            3840,
                            2160,
                        ),
                    "vp9" to VideoDecoder(emptySet(), emptyMap(), 1920, 1080),
                ),
        )

    @Test
    fun playbackInfoBody() {
        val body =
            PlaybackInfoDto(
                userId = id,
                maxStreamingBitrate = capabilities.maxBitrate,
                startTimeTicks = 600_000_000L,
                audioStreamIndex = null,
                subtitleStreamIndex = -1,
                maxAudioChannels = capabilities.maxAudioChannels,
                deviceProfile =
                    capabilities.toDeviceProfile(mapOf(HdrSetting.DolbyVision5 to HdrChoice.On)),
                enableDirectPlay = true,
                enableDirectStream = true,
                enableTranscoding = true,
                allowVideoStreamCopy = true,
                allowAudioStreamCopy = false,
                alwaysBurnInSubtitleWhenTranscoding = false,
            )
        assertEquals(PLAYBACK_INFO, JSON.encodeToString(body))
    }

    /** Every HDR format played and no decoder given: the shortest list of codec profiles. */
    @Test
    fun deviceProfileBodyWithEveryHdrFormat() {
        val profile =
            capabilities
                .copy(
                    hdrFormats =
                        setOf(
                            HdrFormat.Hdr10,
                            HdrFormat.Hdr10Plus,
                            HdrFormat.Hlg,
                            HdrFormat.DolbyVision,
                        ),
                    videoDecoders = emptyMap(),
                )
                .toDeviceProfile()
        assertEquals(DEVICE_PROFILE, JSON.encodeToString(profile))
    }

    @Test
    fun reportBodies() {
        fun progress(audio: Int?, subtitles: Int, paused: Boolean, position: Long, method: String) =
            JSON.encodeToString(
                PlaybackProgressInfo(
                    itemId = id,
                    mediaSourceId = "src",
                    audioStreamIndex = audio,
                    subtitleStreamIndex = subtitles,
                    isPaused = paused,
                    positionTicks = position,
                    playMethod = method,
                    playSessionId = "p1",
                ),
            )
        assertEquals(
            """{"CanSeek":true,"ItemId":"00000000-0000-0000-0000-000000000002",""" +
                """"MediaSourceId":"src","AudioStreamIndex":1,"SubtitleStreamIndex":-1,""" +
                """"IsPaused":false,"IsMuted":false,"PositionTicks":10,"PlayMethod":"DirectPlay",""" +
                """"PlaySessionId":"p1","RepeatMode":"RepeatNone","PlaybackOrder":"Default"}""",
            progress(1, -1, paused = false, 10, "DirectPlay"),
        )
        // No audio track chosen: the field is left out.
        assertEquals(
            """{"CanSeek":true,"ItemId":"00000000-0000-0000-0000-000000000002",""" +
                """"MediaSourceId":"src","SubtitleStreamIndex":3,"IsPaused":true,"IsMuted":false,""" +
                """"PositionTicks":0,"PlayMethod":"Transcode","PlaySessionId":"p1",""" +
                """"RepeatMode":"RepeatNone","PlaybackOrder":"Default"}""",
            progress(null, 3, paused = true, 0, "Transcode"),
        )
        assertEquals(
            """{"ItemId":"00000000-0000-0000-0000-000000000002","MediaSourceId":"src",""" +
                """"PositionTicks":10,"PlaySessionId":"p1","Failed":true}""",
            JSON.encodeToString(PlaybackStopInfo(id, "src", 10, "p1", failed = true)),
        )
    }

    @Test
    fun signInBodies() {
        assertEquals(
            """{"Username":"u","Pw":"p"}""",
            JSON.encodeToString(AuthenticateUserByName("u", Secret("p"))),
        )
        assertEquals(
            """{"Secret":"s"}""",
            JSON.encodeToString(QuickConnectDto(Secret("s"))),
        )
    }

    /**
     * The user's configuration goes back with the two languages changed: ids with dashes, null
     * fields left out, and without a field the app does not know ("Later"), as the SDK.
     */
    @Test
    fun userConfigurationBody() {
        val read =
            JSON.decodeFromString<UserConfiguration>(
                """{"AudioLanguagePreference":null,"PlayDefaultAudioTrack":true,""" +
                    """"SubtitleLanguagePreference":"fre","DisplayMissingEpisodes":false,""" +
                    """"GroupedFolders":[],"SubtitleMode":"Default","DisplayCollectionsView":false,""" +
                    """"EnableLocalPassword":false,"OrderedViews":["00000000000000000000000000000003"],""" +
                    """"LatestItemsExcludes":[],"MyMediaExcludes":[],"HidePlayedInLatest":true,""" +
                    """"RememberAudioSelections":true,"RememberSubtitleSelections":true,""" +
                    """"EnableNextEpisodeAutoPlay":true,"CastReceiverId":null,"Later":1}""",
            )
        assertEquals(
            """{"AudioLanguagePreference":"eng","PlayDefaultAudioTrack":true,""" +
                """"SubtitleLanguagePreference":"","DisplayMissingEpisodes":false,"GroupedFolders":[],""" +
                """"SubtitleMode":"Default","DisplayCollectionsView":false,"EnableLocalPassword":false,""" +
                """"OrderedViews":["00000000-0000-0000-0000-000000000003"],"LatestItemsExcludes":[],""" +
                """"MyMediaExcludes":[],"HidePlayedInLatest":true,"RememberAudioSelections":true,""" +
                """"RememberSubtitleSelections":true,"EnableNextEpisodeAutoPlay":true}""",
            JSON.encodeToString(
                read.copy(audioLanguagePreference = "eng", subtitleLanguagePreference = ""),
            ),
        )
    }

    /** What a real request holds, read by a server on localhost. */
    @Test
    fun headersOfARequest() {
        val server = FakeServer { 200 to "true" }
        try {
            val api = runBlocking {
                testData().connection.api(server.address, token = Secret("tok en"))
            }
            runBlocking {
                api.quickConnectEnabled()
                api.post("/Sessions/Playing/Stopped", PlaybackStopInfo(id, "src", 10, "p1", false))
                api.request(HttpMethod.Post, api.urlOf("/Sessions/Logout"))
            }
            val (get, post, empty) = server.requests
            for (request in server.requests) {
                assertEquals(
                    "application/json, application/octet-stream;q=0.9, */*;q=0.8",
                    request.headers["accept"],
                )
                assertEquals("Crossfin/test", request.headers["user-agent"])
                val authorization = request.headers.getValue("authorization")
                assertEquals(
                    "MediaBrowser Client=\"Crossfin\", Version=\"test\", DeviceId=\"",
                    authorization.substringBefore(api.deviceId),
                )
                assertEquals(
                    "\", Device=\"Crossfin+host+test\", Token=\"tok+en\"",
                    authorization.substringAfter(api.deviceId),
                )
                assertEquals("", request.query)
            }
            assertEquals("GET" to "/QuickConnect/Enabled", get.method to get.path)
            assertFalse("content-type" in get.headers)
            assertEquals("POST" to "/Sessions/Playing/Stopped", post.method to post.path)
            assertEquals("application/json; charset=utf-8", post.headers["content-type"])
            assertEquals(
                "{\"ItemId\":\"$id\",\"MediaSourceId\":\"src\",\"PositionTicks\":10," +
                    "\"PlaySessionId\":\"p1\",\"Failed\":false}",
                post.body,
            )
            assertEquals("POST" to "/Sessions/Logout", empty.method to empty.path)
            assertFalse("content-type" in empty.headers)
            assertEquals("0", empty.headers["content-length"])
            assertEquals("", empty.body)
        } finally {
            server.stop()
        }
    }

    private companion object {
        val PLAYBACK_INFO =
            """{"UserId":"00000000-0000-0000-0000-000000000002","MaxStreamingBitrate":120000000,""" +
                """"StartTimeTicks":600000000,"SubtitleStreamIndex":-1,"MaxAudioChannels":8,""" +
                """"DeviceProfile":{"Name":"Crossfin","MaxStreamingBitrate":120000000,""" +
                """"MaxStaticBitrate":120000000,"DirectPlayProfiles":[{"Container":"mkv,mp4",""" +
                """"AudioCodec":"aac,ac3,eac3,dts","VideoCodec":"h264,hevc,vp9","Type":"Video"}],""" +
                """"TranscodingProfiles":[{"Container":"ts","Type":"Video","VideoCodec":"hevc,h264",""" +
                """"AudioCodec":"aac,ac3,eac3","Protocol":"hls","Conditions":[]}],""" +
                """"ContainerProfiles":[],"CodecProfiles":[{"Type":"Video",""" +
                """"Conditions":[{"Condition":"LessThanEqual","Property":"Width","Value":"3840",""" +
                """"IsRequired":false},{"Condition":"LessThanEqual","Property":"Height","Value":"2160",""" +
                """"IsRequired":false}],"ApplyConditions":[]},{"Type":"VideoAudio",""" +
                """"Conditions":[{"Condition":"LessThanEqual","Property":"AudioChannels","Value":"8",""" +
                """"IsRequired":false}],"ApplyConditions":[]},{"Type":"Video",""" +
                """"Conditions":[{"Condition":"EqualsAny","Property":"VideoProfile",""" +
                """"Value":"main|main 10","IsRequired":false}],"ApplyConditions":[],"Codec":"hevc"},""" +
                """{"Type":"Video","Conditions":[{"Condition":"LessThanEqual","Property":"VideoLevel",""" +
                """"Value":"153","IsRequired":false}],"ApplyConditions":[{"Condition":"Equals",""" +
                """"Property":"VideoProfile","Value":"main","IsRequired":false}],"Codec":"hevc"},""" +
                """{"Type":"Video","Conditions":[{"Condition":"LessThanEqual","Property":"VideoLevel",""" +
                """"Value":"150","IsRequired":false}],"ApplyConditions":[{"Condition":"Equals",""" +
                """"Property":"VideoProfile","Value":"main 10","IsRequired":false}],"Codec":"hevc"},""" +
                """{"Type":"Video","Conditions":[{"Condition":"LessThanEqual","Property":"Width",""" +
                """"Value":"3840","IsRequired":false},{"Condition":"LessThanEqual","Property":"Height",""" +
                """"Value":"2160","IsRequired":false}],"ApplyConditions":[],"Codec":"hevc"},""" +
                """{"Type":"Video","Conditions":[{"Condition":"LessThanEqual","Property":"Width",""" +
                """"Value":"1920","IsRequired":false},{"Condition":"LessThanEqual","Property":"Height",""" +
                """"Value":"1080","IsRequired":false}],"ApplyConditions":[],"Codec":"vp9"},""" +
                """{"Type":"Video","Conditions":[{"Condition":"NotEquals","Property":"VideoRangeType",""" +
                """"Value":"HLG|DOVIWithHLG|DOVIWithEL|DOVIWithELHDR10Plus|DOVIInvalid",""" +
                """"IsRequired":false}],"ApplyConditions":[{"Condition":"EqualsAny",""" +
                """"Property":"VideoRangeType",""" +
                """"Value":"HLG|DOVIWithHLG|DOVIWithEL|DOVIWithELHDR10Plus|DOVIInvalid",""" +
                """"IsRequired":false}],"Codec":"hevc"},{"Type":"Video",""" +
                """"Conditions":[{"Condition":"NotEquals","Property":"VideoRangeType",""" +
                """"Value":"HLG|DOVIWithHLG|DOVIWithEL|DOVIWithELHDR10Plus|DOVIInvalid",""" +
                """"IsRequired":false}],"ApplyConditions":[{"Condition":"EqualsAny",""" +
                """"Property":"VideoRangeType",""" +
                """"Value":"HLG|DOVIWithHLG|DOVIWithEL|DOVIWithELHDR10Plus|DOVIInvalid",""" +
                """"IsRequired":false}],"Codec":"av1"}],"SubtitleProfiles":[{"Format":"srt",""" +
                """"Method":"External"},{"Format":"vtt","Method":"External"},{"Format":"pgssub",""" +
                """"Method":"Embed"}]},"EnableDirectPlay":true,"EnableDirectStream":true,""" +
                """"EnableTranscoding":true,"AllowVideoStreamCopy":true,"AllowAudioStreamCopy":false,""" +
                """"AlwaysBurnInSubtitleWhenTranscoding":false}"""

        val DEVICE_PROFILE =
            """{"Name":"Crossfin","MaxStreamingBitrate":120000000,"MaxStaticBitrate":120000000,""" +
                """"DirectPlayProfiles":[{"Container":"mkv,mp4","AudioCodec":"aac,ac3,eac3,dts",""" +
                """"VideoCodec":"h264,hevc,vp9","Type":"Video"}],""" +
                """"TranscodingProfiles":[{"Container":"ts","Type":"Video","VideoCodec":"hevc,h264",""" +
                """"AudioCodec":"aac,ac3,eac3","Protocol":"hls","Conditions":[]}],""" +
                """"ContainerProfiles":[],"CodecProfiles":[{"Type":"Video",""" +
                """"Conditions":[{"Condition":"LessThanEqual","Property":"Width","Value":"3840",""" +
                """"IsRequired":false},{"Condition":"LessThanEqual","Property":"Height","Value":"2160",""" +
                """"IsRequired":false}],"ApplyConditions":[]},{"Type":"VideoAudio",""" +
                """"Conditions":[{"Condition":"LessThanEqual","Property":"AudioChannels","Value":"8",""" +
                """"IsRequired":false}],"ApplyConditions":[]},{"Type":"Video",""" +
                """"Conditions":[{"Condition":"NotEquals","Property":"VideoRangeType",""" +
                """"Value":"DOVIInvalid","IsRequired":false}],""" +
                """"ApplyConditions":[{"Condition":"EqualsAny","Property":"VideoRangeType",""" +
                """"Value":"DOVIInvalid","IsRequired":false}],"Codec":"hevc"},{"Type":"Video",""" +
                """"Conditions":[{"Condition":"NotEquals","Property":"VideoRangeType",""" +
                """"Value":"DOVIInvalid","IsRequired":false}],""" +
                """"ApplyConditions":[{"Condition":"EqualsAny","Property":"VideoRangeType",""" +
                """"Value":"DOVIInvalid","IsRequired":false}],"Codec":"av1"}],""" +
                """"SubtitleProfiles":[{"Format":"srt","Method":"External"},{"Format":"vtt",""" +
                """"Method":"External"},{"Format":"pgssub","Method":"Embed"}]}"""
    }
}
