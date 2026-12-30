package dev.naison.crossfin.data.jellyfin

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.naison.crossfin.core.AudioChoice
import dev.naison.crossfin.core.Chapter
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageType
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.MediaSegment
import dev.naison.crossfin.core.PlayMethod
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.SegmentKind
import dev.naison.crossfin.core.SubtitleChoice
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.TrackChoice
import dev.naison.crossfin.core.TrackOverride
import dev.naison.crossfin.core.TranscodeReason
import dev.naison.crossfin.core.TrickplayImage
import dev.naison.crossfin.core.VideoDecoder
import dev.naison.crossfin.core.image
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** What the app reads from the server's JSON. The JSON is written as server 12.4 writes it. */
class MappingTest {
    private inline fun <reified T> json(text: String): T = JSON.decodeFromString(text)

    @Test
    fun ticks() {
        assertEquals(90.seconds, 900_000_000L.ticksToDuration())
        assertEquals(900_000_000L, 90.seconds.toTicks())
    }

    @Test
    fun errors() {
        fun status(status: Int) = RequestFailure.Status(status).toDataError()
        assertEquals(DataError.Unauthorized, status(401))
        assertEquals(DataError.Forbidden, status(403))
        assertEquals(DataError.NotFound, status(404))
        assertEquals(DataError.Unexpected, status(500))
        assertEquals(DataError.Unreachable, status(502))
        assertEquals(DataError.Unreachable, status(503))
        assertEquals(DataError.Unreachable, status(504))
        assertEquals(DataError.Unexpected, RequestFailure.Unusable("x").toDataError())
        // Timeouts, failed TLS handshakes and other I/O failures: ClientFailuresTest.
        assertEquals(DataError.Unreachable, RequestFailure.Unreachable("x").toDataError())
    }

    @Test
    fun addressesTriedForAnIp() {
        // Board SignAddrErr and HandSign: the order of the Jellyfin SDK the app used before.
        val candidates = addressCandidates("192.168.1.20")
        assertEquals(
            listOf(
                "https://192.168.1.20",
                "https://192.168.1.20:8096",
                "https://192.168.1.20:8920",
                "http://192.168.1.20",
                "http://192.168.1.20:8096",
            ),
            candidates,
        )
    }

    @Test
    fun featuredTitle() {
        val id = "00000000-0000-0000-0000-000000000001"
        val title =
            json<BaseItemDto>(
                    """{"Name":"Film","ServerId":"s","Id":"00000000000000000000000000000001","Overview":"Summary","Genres":["Adventure","Drama"],"RunTimeTicks":600000000,"ProductionYear":2026,"IsFolder":false,"Type":"Movie","ImageTags":{"Primary":"poster","Logo":"logo"},"BackdropImageTags":["tag"],"Status":"Released","MediaType":"Video"}""",
                )
                .toFeaturedTitle()
        assertEquals(Image(id, ImageType.Logo, "logo"), title.logo)
        assertEquals(ItemKind.Film, title.item.kind)
        assertEquals(2026, title.item.year)
        assertEquals(60.seconds, title.item.runtime)
        assertEquals("Summary", title.overview)
        assertEquals(listOf("Adventure", "Drama"), title.genres)
        assertEquals(Image(id, ImageType.Backdrop, "tag"), title.item.backdropImage)
        assertEquals(Image(id, ImageType.Primary, "poster"), title.item.primaryImage)
        assertFalse(title.running)
    }

    @Test
    fun noOwnLogoGivesNone() {
        // An episode's parent logo is its show's title, not the episode's: not used.
        val episode =
            json<BaseItemDto>(
                """{"Id":"00000000000000000000000000000004","Type":"Episode","ParentLogoItemId":"00000000000000000000000000000005","ParentLogoImageTag":"show","ImageTags":{"Primary":"still"}}""",
            )
        assertNull(episode.logoImage())
    }

    @Test
    fun hdr() {
        assertEquals(HdrFormat.DolbyVision, "DOVIWithHDR10".toHdrFormat())
        assertEquals(HdrFormat.Hdr10, "HDR10".toHdrFormat())
        assertEquals(HdrFormat.Hdr10Plus, "HDR10Plus".toHdrFormat())
        assertNull("SDR".toHdrFormat())
        assertNull("Unknown".toHdrFormat())
        assertNull("SomethingNew".toHdrFormat())
    }

    @Test
    fun subtitleTracks() {
        val api = testApi("http://server.invalid:8096")
        val external =
            subtitle("External", "/Videos/abc/def/Subtitles/3/0/Stream.srt?ApiKey=x")
                .toSubtitleTrack(api)
        assertEquals(SubtitleDelivery.External, external.delivery)
        assertEquals(
            "http://server.invalid:8096/Videos/abc/def/Subtitles/3/0/Stream.srt",
            external.url,
        )
        assertEquals("srt", external.urlFormat)

        val burned = subtitle("Encode", null).toSubtitleTrack(api)
        assertEquals(SubtitleDelivery.BurnedIn, burned.delivery)
        assertNull(burned.url)
        assertEquals(
            SubtitleDelivery.Embedded,
            subtitle("Embed", null).toSubtitleTrack(api).delivery,
        )
        assertEquals(SubtitleDelivery.Embedded, subtitle("Hls", null).toSubtitleTrack(api).delivery)
        // "Drop", no method and a method the app does not know: as before, drawn by the server.
        for (method in listOf("Drop", null, "SomethingNew")) {
            assertEquals(
                SubtitleDelivery.BurnedIn,
                subtitle(method, null).toSubtitleTrack(api).delivery,
            )
        }
    }

    @Test
    fun profileDeclaresTextSubtitlesExternal() {
        val profile =
            PlayerCapabilities(
                    containers = setOf("mkv", "mp4"),
                    videoCodecs = setOf("h264", "hevc"),
                    audioCodecs = setOf("aac", "ac3", "eac3", "dts"),
                    hdrFormats = setOf(HdrFormat.Hdr10),
                    maxWidth = 3840,
                    maxHeight = 2160,
                    maxAudioChannels = 8,
                    maxBitrate = 120_000_000,
                    externalSubtitleFormats = setOf("srt", "vtt"),
                    embeddedSubtitleFormats = setOf("pgssub"),
                )
                .toDeviceProfile()
        assertEquals(
            setOf("srt" to "External", "vtt" to "External", "pgssub" to "Embed"),
            profile.subtitleProfiles.map { it.format to it.method }.toSet(),
        )
        val transcode = profile.transcodingProfiles.single()
        assertEquals("hevc,h264", transcode.videoCodec)
        assertEquals("aac,ac3,eac3", transcode.audioCodec)
        // HDR10 is playable, Dolby Vision without fallback is not.
        val range =
            profile.codecProfiles.first { it.codec == "hevc" }.applyConditions.single().value
        assertEquals(false, "HDR10" in range.split('|'))
        assertEquals(true, "DOVI" in range.split('|'))
    }

    private val capabilities =
        PlayerCapabilities(
            containers = setOf("mkv"),
            videoCodecs = setOf("h264", "hevc"),
            audioCodecs = setOf("aac"),
            hdrFormats = setOf(HdrFormat.Hdr10, HdrFormat.DolbyVision),
            maxWidth = 3840,
            maxHeight = 2160,
            maxAudioChannels = 6,
            maxBitrate = 120_000_000,
            externalSubtitleFormats = setOf("srt"),
            embeddedSubtitleFormats = emptySet(),
        )

    @Test
    fun decodersLimitProfilesLevelsAndSizePerCodec() {
        val profile =
            capabilities
                .copy(
                    videoDecoders =
                        mapOf(
                            "hevc" to
                                VideoDecoder(
                                    setOf("main", "main 10"),
                                    mapOf("main" to 153, "main 10" to 150),
                                    3840,
                                    2160,
                                ),
                        ),
                )
                .toDeviceProfile()
        val hevc = profile.codecProfiles.filter { it.codec == "hevc" }
        val conditions = hevc.map { codec ->
            codec.conditions.map { "${it.property} ${it.condition} ${it.value}" } to
                codec.applyConditions.map { "${it.property} ${it.condition} ${it.value}" }
        }
        assertTrue(
            listOf("VideoProfile EqualsAny main|main 10") to emptyList<String>() in conditions,
            "$conditions",
        )
        assertTrue(
            listOf("VideoLevel LessThanEqual 153") to listOf("VideoProfile Equals main") in
                conditions,
            "$conditions",
        )
        assertTrue(
            listOf("VideoLevel LessThanEqual 150") to listOf("VideoProfile Equals main 10") in
                conditions,
            "$conditions",
        )
        assertTrue(
            listOf("Width LessThanEqual 3840", "Height LessThanEqual 2160") to
                emptyList<String>() in conditions,
            "$conditions",
        )
        // No decoder given: no per-codec profile, as before.
        assertEquals(
            emptyList(),
            capabilities.toDeviceProfile().codecProfiles.filter { it.codec == "h264" },
        )
    }

    @Test
    fun dolbyVisionProfile7() {
        fun unsupported(capabilities: PlayerCapabilities) =
            capabilities
                .toDeviceProfile()
                .codecProfiles
                .first { it.codec == "hevc" }
                .applyConditions
                .single()
                .value
                .split('|')
        assertTrue(
            "DOVIWithEL" !in
                unsupported(
                    capabilities.copy(
                        hdrFormats = setOf(HdrFormat.DolbyVision, HdrFormat.Hdr10Plus),
                    ),
                ),
        )
        val without7 =
            unsupported(
                capabilities.copy(
                    hdrFormats = setOf(HdrFormat.DolbyVision, HdrFormat.Hdr10Plus),
                    dolbyVisionProfile7 = false,
                ),
            )
        assertTrue("DOVIWithEL" in without7 && "DOVIWithELHDR10Plus" in without7, "$without7")
        assertTrue("DOVI" !in without7)
    }

    /**
     * "HDR formats" (SetAdvHdr): On and Off override what the decoders report, per range type as
     * jellyfin-androidtv.
     */
    @Test
    fun hdrFormatsForcedOnOrOff() {
        fun unsupported(hdr: Map<HdrSetting, HdrChoice>) =
            capabilities
                .copy(hdrFormats = setOf(HdrFormat.Hdr10), dolbyVisionProfile7 = false)
                .toDeviceProfile(hdr)
                .codecProfiles
                .firstOrNull { it.codec == "hevc" }
                ?.applyConditions
                ?.single()
                ?.value
                .orEmpty()
                .split('|')
                .filter { it.isNotEmpty() }
        val auto = unsupported(emptyMap())
        assertTrue("HDR10" !in auto && "DOVI" in auto && "DOVIWithEL" in auto, "$auto")
        val forced =
            unsupported(
                mapOf(
                    HdrSetting.Hdr10 to HdrChoice.Off,
                    HdrSetting.DolbyVision7 to HdrChoice.On,
                    HdrSetting.DolbyVision5 to HdrChoice.On,
                ),
            )
        assertTrue(
            "DOVIWithEL" !in forced && "DOVIWithELHDR10Plus" !in forced && "DOVI" !in forced,
            "$forced",
        )
        // HDR10 off: HDR10+ and Dolby Vision 8 on an HDR10 base, which follow it on Auto, go with
        // it.
        assertTrue(
            "HDR10" in forced && "HDR10Plus" in forced && "DOVIWithHDR10" in forced,
            "$forced",
        )
        val hdr10On =
            capabilities
                .copy(hdrFormats = setOf(HdrFormat.Hlg))
                .toDeviceProfile(mapOf(HdrSetting.Hdr10 to HdrChoice.On))
                .codecProfiles
                .firstOrNull { it.codec == "hevc" }
                ?.applyConditions
                ?.single()
                ?.value
                .orEmpty()
                .split('|')
        assertTrue(
            "HDR10" !in hdr10On && "HDR10Plus" !in hdr10On && "DOVIWithHDR10" !in hdr10On,
            "$hdr10On",
        )
        // Off for HDR10+ or Dolby Vision 8 wins over the HDR10 they would fall back to.
        val off =
            unsupported(
                mapOf(
                    HdrSetting.Hdr10Plus to HdrChoice.Off,
                    HdrSetting.DolbyVision8 to HdrChoice.Off,
                ),
            )
        assertTrue(
            "HDR10" !in off &&
                "HDR10Plus" in off &&
                "DOVIWithHDR10" in off &&
                "DOVIWithHDR10Plus" in off,
            "$off",
        )
    }

    @Test
    fun hdr10PlusPlaysWhereHdr10Plays() {
        fun unsupported(hdr: Set<HdrFormat>) =
            capabilities
                .copy(hdrFormats = hdr)
                .toDeviceProfile()
                .codecProfiles
                .firstOrNull { it.codec == "hevc" }
                ?.applyConditions
                ?.single()
                ?.value
                .orEmpty()
                .split('|')
        val hdr10 = unsupported(setOf(HdrFormat.Hdr10))
        assertTrue("HDR10Plus" !in hdr10 && "DOVIWithHDR10Plus" !in hdr10, "$hdr10")
        val none = unsupported(emptySet())
        assertTrue("HDR10Plus" in none && "DOVIWithHDR10Plus" in none, "$none")
    }

    @Test
    fun serverTrackChoice() {
        val source =
            json<MediaSourceInfo>(
                """{"Protocol":"File","Id":"source","Type":"Default","Container":"mkv","IsRemote":false,"SupportsTranscoding":true,"SupportsDirectStream":true,"SupportsDirectPlay":true,"TranscodingSubProtocol":"http","DefaultAudioStreamIndex":1,"DefaultSubtitleStreamIndex":-1}""",
            )
        assertEquals(TrackChoice(1, null), source.toTrackChoice())
        assertEquals(TrackChoice(1, 3), source.copy(defaultSubtitleStreamIndex = 3).toTrackChoice())
        assertEquals(PlayMethod.DirectPlay, source.playMethod())
        assertEquals(PlayMethod.DirectStream, source.copy(supportsDirectPlay = false).playMethod())
        assertEquals(
            PlayMethod.Transcode,
            source.copy(supportsDirectPlay = false, supportsDirectStream = false).playMethod(),
        )
    }

    @Test
    fun transcodeReasonsOfTheUrl() {
        val url =
            "/videos/1/master.m3u8?DeviceId=d&VideoCodec=hevc,h264&TranscodeReasons=ContainerNotSupported,AudioCodecNotSupported,SomethingNew&api_key=t"
        assertEquals(
            listOf(TranscodeReason.ContainerNotSupported, TranscodeReason.AudioCodecNotSupported),
            urlReasons(url),
        )
        assertEquals(emptyList(), urlReasons("/videos/1/master.m3u8?DeviceId=d"))
        // Every reason of server 12.4 (TranscodeReason) has its core twin.
        val reasons =
            "ContainerNotSupported VideoCodecNotSupported AudioCodecNotSupported " +
                "SubtitleCodecNotSupported AudioIsExternal SecondaryAudioNotSupported " +
                "VideoProfileNotSupported VideoLevelNotSupported VideoResolutionNotSupported " +
                "VideoBitDepthNotSupported VideoFramerateNotSupported RefFramesNotSupported " +
                "AnamorphicVideoNotSupported InterlacedVideoNotSupported " +
                "AudioChannelsNotSupported AudioProfileNotSupported " +
                "AudioSampleRateNotSupported AudioBitDepthNotSupported " +
                "ContainerBitrateExceedsLimit VideoBitrateNotSupported " +
                "AudioBitrateNotSupported UnknownVideoStreamInfo UnknownAudioStreamInfo " +
                "DirectPlayError VideoRangeTypeNotSupported VideoCodecTagNotSupported " +
                "StreamCountExceedsLimit VideoRotationNotSupported"
        reasons.split(' ').forEach { assertEquals(it, reasonOf(it)?.name) }
        assertNull(reasonOf("SomethingNew"))
    }

    @Test
    fun accountStore() = runBlocking {
        val file = Files.createTempDirectory("store").resolve("test.preferences_pb").toFile()
        val store = AccountStore(PreferenceDataStoreFactory.create { file })
        val id = store.deviceId()
        assertEquals(id, store.deviceId())

        val a = StoredAccount("s", "Server", "http://a", "u1", "One", Secret("t1"))
        val b = a.copy(userId = "u2", userName = "Two", token = Secret("t2"))
        store.save(a)
        store.save(b)
        store.save(a.copy(token = Secret("t3")))
        assertEquals(listOf(b, a.copy(token = Secret("t3"))), store.accounts.first())
        assertEquals(Secret("t3"), store.last()?.token)
        store.remove(a)
        assertEquals(listOf(b), store.accounts.first())
        assertNull(store.last())
    }

    @Test
    fun trackOverridesAreKeptPerAccountAndLeaveWithIt() = runBlocking {
        val file = Files.createTempDirectory("store").resolve("test.preferences_pb").toFile()
        val prefs = PreferenceDataStoreFactory.create { file }
        val store = AccountStore(prefs)
        val a = StoredAccount("s", "Server", "http://a", "u1", "One", Secret("t1"))
        val b = a.copy(userId = "u2", userName = "Two", token = Secret("t2"))
        store.save(a)
        store.save(b)
        val french = TrackOverride(AudioChoice("fre", 2), SubtitleChoice(index = null))
        store.changeTrackOverride(a, "show") { french }
        store.changeTrackOverride(b, "show") {
            it.copy(subtitles = SubtitleChoice("eng", forced = true, external = true, index = 4))
        }
        assertEquals(french, store.trackOverride(a, "show"))
        assertEquals(
            TrackOverride(
                subtitles = SubtitleChoice("eng", forced = true, external = true, index = 4),
            ),
            store.trackOverride(b, "show"),
        )
        assertEquals(TrackOverride(), store.trackOverride(a, "film"))
        // An override without a choice is removed, and so are those of an account that leaves.
        store.changeTrackOverride(b, "show") { TrackOverride() }
        store.remove(a)
        assertTrue(prefs.data.first().asMap().keys.none { it.name.startsWith("tracks/") })
        prefs.edit { it[stringPreferencesKey("tracks/s/u2/show")] = "not json" }
        assertEquals(TrackOverride(), store.trackOverride(b, "show"))
    }

    @Test
    fun unreadableAccountsCountAsNone() = runBlocking {
        val file = Files.createTempDirectory("store").resolve("test.preferences_pb").toFile()
        val prefs = PreferenceDataStoreFactory.create { file }
        prefs.edit { it[stringPreferencesKey("accounts")] = "not json" }
        assertEquals(emptyList(), AccountStore(prefs).accounts.first())
    }

    /**
     * An account list with a field that this version does not know is read, and a save keeps it.
     */
    @Test
    fun savedAccountsWithAnUnknownFieldAreKept() = runBlocking {
        val file = Files.createTempDirectory("store").resolve("test.preferences_pb").toFile()
        val prefs = PreferenceDataStoreFactory.create { file }
        prefs.edit {
            it[stringPreferencesKey("accounts")] =
                """[{"serverId":"s","serverName":"Server","address":"http://a","userId":"u1","userName":"One","token":"t1","later":1}]"""
        }
        val store = AccountStore(prefs)
        val a = StoredAccount("s", "Server", "http://a", "u1", "One", Secret("t1"))
        assertEquals(listOf(a), store.accounts.first())
        val b = a.copy(userId = "u2", userName = "Two", token = Secret("t2"))
        store.save(b)
        assertEquals(listOf(a, b), store.accounts.first())
        // The token is saved as before, as plain text; printing the account does not show it.
        val saved = prefs.data.first()[stringPreferencesKey("accounts")].orEmpty()
        assertTrue(""""token":"t1"""" in saved && """"token":"t2"""" in saved, saved)
        assertFalse("t1" in a.toString(), a.toString())
    }

    @Test
    fun theTokenOfAServerUrlIsTakenOut() {
        val master = "http://a/videos/1/master.m3u8"
        assertEquals("$master?DeviceId=d&x=1", withoutToken("$master?DeviceId=d&ApiKey=t&x=1"))
        assertEquals("$master?DeviceId=d", withoutToken("$master?DeviceId=d&api_key=t"))
        assertEquals("$master?x=1", withoutToken("$master?ApiKey=t&x=1"))
        assertEquals(master, withoutToken("$master?ApiKey=t"))
        assertEquals("$master?DeviceId=d", withoutToken("$master?DeviceId=d"))
    }

    @Test
    fun chapters() {
        val withImage =
            json<ChapterInfo>(
                """{"StartPositionTicks":900000000,"Name":"Opening","ImagePath":"/config/chapter.jpg","ImageDateModified":"2026-01-02T03:04:05.0000000Z","ImageTag":"tag"}""",
            )
        assertEquals(
            Chapter("Opening", 90.seconds, Image("item", ImageType.Chapter, "tag", index = 2)),
            withImage.toChapter("item", 2),
        )
        val bare =
            json<ChapterInfo>(
                    """{"StartPositionTicks":900000000,"ImageDateModified":"0001-01-01T00:00:00.0000000Z"}""",
                )
                .toChapter("item", 0)
        assertNull(bare.name)
        assertNull(bare.image)
    }

    @Test
    fun chapterAndBackdropUrlsHaveTheirIndex() {
        val data = signedInData("http://server.invalid:8096")
        val url =
            checkNotNull(
                data.images.url(
                    Image("00000000000000000000000000000002", ImageType.Chapter, "tag", 4),
                    256,
                    144,
                ),
            )
        assertTrue("/Items/00000000-0000-0000-0000-000000000002/Images/Chapter?" in url, url)
        assertTrue("imageIndex=4" in url, url)
        // A backdrop after the first has its index too; the first, none.
        val second =
            checkNotNull(
                data.images.url(
                    Image("00000000000000000000000000000002", ImageType.Backdrop, "tag", 1),
                    1920,
                    1080,
                ),
            )
        assertTrue("imageIndex=1" in second, second)
        val first =
            checkNotNull(
                data.images.url(
                    Image("00000000000000000000000000000002", ImageType.Backdrop, "tag"),
                    1920,
                    1080,
                ),
            )
        assertTrue("imageIndex" !in first, first)
        assertNull(data.images.url(Image("not an id", ImageType.Backdrop, "tag"), 1920, 1080))
        runBlocking { data.connection.signOut() }
    }

    @Test
    fun segments() {
        fun segment(type: String) =
            json<MediaSegmentDto>(
                    """{"Id":"00000000000000000000000000000006","ItemId":"00000000000000000000000000000002","Type":$type,"StartTicks":100000000,"EndTicks":900000000}""",
                )
                .toMediaSegment()
        assertEquals(
            MediaSegment(SegmentKind.Intro, 10.seconds, 90.seconds),
            segment("\"Intro\""),
        )
        assertEquals(SegmentKind.Recap, segment("\"Recap\"")?.kind)
        assertEquals(SegmentKind.Preview, segment("\"Preview\"")?.kind)
        assertEquals(SegmentKind.Credits, segment("\"Outro\"")?.kind)
        assertEquals(SegmentKind.Ad, segment("\"Commercial\"")?.kind)
        assertNull(segment("\"Unknown\""))
        // A type the app does not know, and none: left out too.
        assertNull(segment("\"SomethingNew\""))
        assertNull(segment("null"))
    }

    @Test
    fun trickplayGeometryAndSheetsComeFromTheServer() {
        fun info(count: Int) =
            json<TrickplayInfoDto>(
                """{"Width":320,"Height":180,"TileWidth":10,"TileHeight":10,"ThumbnailCount":$count,"Interval":10000,"Bandwidth":0}""",
            )
        val trickplay = info(201).toTrickplay(Secret("a")) { "sheet$it" }
        assertEquals(10.seconds, trickplay.interval)
        assertEquals(listOf("sheet0", "sheet1", "sheet2"), trickplay.sheetUrls)
        assertEquals(TrickplayImage("sheet2", 0, 0), trickplay.image(200))
        assertEquals(TrickplayImage("sheet0", 9 * 320, 9 * 180), trickplay.image(99))
        assertEquals(
            listOf("sheet0"),
            info(100).toTrickplay(Secret("a")) { "sheet$it" }.sheetUrls,
        )
    }

    @Test
    fun sourceFacts() {
        val source =
            json<MediaSourceInfo>(
                    """{"Protocol":"File","Id":"source","Type":"Default","Container":"mkv","Size":2970000000,"Bitrate":7700000,"SupportsTranscoding":true,"SupportsDirectStream":true,"SupportsDirectPlay":true,"MediaStreams":[{"Codec":"hevc","ColorSpace":"bt709","VideoRange":"SDR","VideoRangeType":"SDR","IsInterlaced":false,"BitRate":7100000,"BitDepth":8,"IsDefault":true,"IsForced":false,"IsHearingImpaired":false,"Height":1080,"Width":1920,"RealFrameRate":24,"ReferenceFrameRate":23.976,"Profile":"Main","Type":"Video","Index":0,"IsExternal":false,"IsTextSubtitleStream":false,"SupportsExternalStream":false,"PixelFormat":"yuv420p","Level":120}]}""",
                )
                .toSourceFacts()
        assertEquals("mkv", source.container)
        assertEquals(7_700_000, source.bitrate)
        assertEquals(2_970_000_000L, source.size)
        val facts = checkNotNull(source.video)
        assertEquals("hevc", facts.codec)
        assertEquals("Main", facts.profile)
        assertEquals(120.0, facts.level)
        assertEquals(7_100_000, facts.bitrate)
        assertEquals(23.976f, facts.frameRate)
        assertEquals(8, facts.bitDepth)
        assertEquals("yuv420p", facts.pixelFormat)
        assertNull(facts.hdr)
        assertEquals("bt709", facts.colorSpace)
    }

    @Test
    fun neighboursInTheServerOrder() {
        // What adjacentTo answers (UserViewBuilder.FilterForAdjacency, 12.4): up to one entry on
        // each side. A season border: last of season 1, first of season 2, second of season 2.
        assertEquals("s1e10" to "s2e2", listOf("s1e10", "s2e1", "s2e2").around { it == "s2e1" })
        // A special placed by the server between two episodes is a neighbour like any other.
        assertEquals(
            "special" to "s2e1",
            listOf("special", "s1e10", "s2e1").around { it == "s1e10" },
        )
        // First and last episode of the show.
        assertEquals(null to "s1e2", listOf("s1e1", "s1e2").around { it == "s1e1" })
        assertEquals("s3e7" to null, listOf("s3e7", "s3e8").around { it == "s3e8" })
        // The only episode, or one the server left out.
        assertEquals(null to null, listOf("s1e1").around { it == "s1e1" })
        assertEquals(null to null, emptyList<String>().around { it == "s1e1" })
    }

    @Test
    fun audioFactsForStatistics() {
        val track =
            json<MediaStream>(
                    """{"Codec":"eac3","Language":"eng","DisplayTitle":"English - Dolby Digital+ - 5.1 - Default","IsInterlaced":false,"ChannelLayout":"5.1","BitRate":640000,"Channels":6,"SampleRate":48000,"IsDefault":true,"IsForced":false,"IsHearingImpaired":false,"Type":"Audio","Index":1,"IsExternal":false,"IsTextSubtitleStream":false,"SupportsExternalStream":false}""",
                )
                .toAudioTrack()
        assertEquals(
            Triple(6, 640_000, 48_000),
            Triple(track.channels, track.bitrate, track.sampleRate),
        )
        assertEquals("eng", track.language)
        assertEquals("English - Dolby Digital+ - 5.1 - Default", track.serverLabel)
        assertTrue(track.isDefault)
    }

    private fun subtitle(method: String?, url: String?) =
        json<MediaStream>(
            """{"Codec":"subrip","IsInterlaced":false,"IsDefault":false,"IsForced":false,"IsHearingImpaired":false,"Type":"Subtitle","Index":3,"IsExternal":true,"IsTextSubtitleStream":true,"SupportsExternalStream":true""" +
                (method?.let { ""","DeliveryMethod":"$it"""" } ?: "") +
                (url?.let { ""","DeliveryUrl":"$it"""" } ?: "") +
                "}",
        )
}
