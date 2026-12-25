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
import dev.naison.crossfin.core.TrickplayPicture
import dev.naison.crossfin.core.VideoDecoder
import dev.naison.crossfin.core.picture
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.exception.InvalidContentException
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.exception.SecureConnectionException
import org.jellyfin.sdk.api.client.exception.TimeoutException
import org.jellyfin.sdk.discovery.AddressCandidateHelper
import org.jellyfin.sdk.model.DateTime
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ChapterInfo
import org.jellyfin.sdk.model.api.MediaProtocol
import org.jellyfin.sdk.model.api.MediaSegmentDto
import org.jellyfin.sdk.model.api.MediaSegmentType
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaSourceType
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.jellyfin.sdk.model.api.TrickplayInfoDto
import org.jellyfin.sdk.model.api.VideoRangeType

class MappingTest {
    init {
        useAndroidLog()
    }

    @Test
    fun ticks() {
        assertEquals(90.seconds, 900_000_000L.ticksToDuration())
        assertEquals(900_000_000L, 90.seconds.toTicks())
    }

    @Test
    fun errors() {
        assertEquals(DataError.Unauthorized, InvalidStatusException(401).toDataError())
        assertEquals(DataError.Forbidden, InvalidStatusException(403).toDataError())
        assertEquals(DataError.NotFound, InvalidStatusException(404).toDataError())
        assertEquals(DataError.Unexpected, InvalidStatusException(500).toDataError())
        assertEquals(DataError.Unreachable, InvalidStatusException(502).toDataError())
        assertEquals(DataError.Unreachable, InvalidStatusException(504).toDataError())
        assertEquals(DataError.Unexpected, InvalidContentException().toDataError())
        assertEquals(DataError.Unreachable, TimeoutException().toDataError())
        assertEquals(DataError.Unreachable, SecureConnectionException().toDataError())
        assertEquals(DataError.Unreachable, ApiClientException().toDataError())
    }

    @Test
    fun addressesTriedForAnIp() {
        // Board SignAddrErr and HandSign: this order was read in the SDK source.
        val candidates =
            AddressCandidateHelper("192.168.1.20").apply { addCommonCandidates() }.getCandidates()
        assertEquals(
            listOf(
                "https://192.168.1.20",
                "https://192.168.1.20:8096",
                "https://192.168.1.20:8920",
                "http://192.168.1.20",
                "http://192.168.1.20:8096",
            ),
            candidates.toList(),
        )
    }

    @Test
    fun featuredTitle() {
        val id = java.util.UUID.fromString("00000000-0000-0000-0000-000000000001")
        val title =
            BaseItemDto(
                    id = id,
                    type = BaseItemKind.MOVIE,
                    name = "Film",
                    productionYear = 2026,
                    runTimeTicks = 600_000_000L,
                    overview = "Summary",
                    genres = listOf("Adventure", "Drama"),
                    backdropImageTags = listOf("tag"),
                    imageTags = mapOf(org.jellyfin.sdk.model.api.ImageType.LOGO to "logo"),
                )
                .toFeaturedTitle()
        assertEquals(Image(id.toString(), ImageType.Logo, "logo"), title.logo)
        assertEquals(ItemKind.Movie, title.item.kind)
        assertEquals(2026, title.item.year)
        assertEquals(60.seconds, title.item.runtime)
        assertEquals("Summary", title.overview)
        assertEquals(listOf("Adventure", "Drama"), title.genres)
        assertEquals(Image(id.toString(), ImageType.Backdrop, "tag"), title.item.backdropImage)
    }

    @Test
    fun noOwnLogoGivesNone() {
        // An episode's parent logo is its show's title, not the episode's: not used.
        val episode =
            BaseItemDto(
                id = java.util.UUID.randomUUID(),
                type = BaseItemKind.EPISODE,
                parentLogoItemId = java.util.UUID.randomUUID(),
                parentLogoImageTag = "show",
            )
        assertNull(episode.logoImage())
    }

    @Test
    fun hdr() {
        assertEquals(HdrFormat.DolbyVision, VideoRangeType.DOVI_WITH_HDR10.toHdrFormat())
        assertEquals(HdrFormat.Hdr10, VideoRangeType.HDR10.toHdrFormat())
        assertNull(VideoRangeType.SDR.toHdrFormat())
    }

    @Test
    fun subtitleTracks() {
        val api = testJellyfin().createApi(baseUrl = "http://server.invalid:8096")
        val external =
            subtitle(
                    SubtitleDeliveryMethod.EXTERNAL,
                    "/Videos/abc/def/Subtitles/3/0/Stream.srt?ApiKey=x",
                )
                .toSubtitleTrack(api)
        assertEquals(SubtitleDelivery.External, external.delivery)
        assertEquals(
            "http://server.invalid:8096/Videos/abc/def/Subtitles/3/0/Stream.srt",
            external.url,
        )
        assertEquals("srt", external.urlFormat)

        val burned = subtitle(SubtitleDeliveryMethod.ENCODE, null).toSubtitleTrack(api)
        assertEquals(SubtitleDelivery.BurnedIn, burned.delivery)
        assertNull(burned.url)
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
            setOf(
                "srt" to SubtitleDeliveryMethod.EXTERNAL,
                "vtt" to SubtitleDeliveryMethod.EXTERNAL,
                "pgssub" to SubtitleDeliveryMethod.EMBED,
            ),
            profile.subtitleProfiles.orEmpty().map { it.format to it.method }.toSet(),
        )
        val transcode = profile.transcodingProfiles.orEmpty().single()
        assertEquals("hevc,h264", transcode.videoCodec)
        assertEquals("aac,ac3,eac3", transcode.audioCodec)
        // HDR10 is playable, Dolby Vision without fallback is not.
        val range =
            profile.codecProfiles
                .orEmpty()
                .first { it.codec == "hevc" }
                .applyConditions
                .single()
                .value
                .orEmpty()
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
        val hevc = profile.codecProfiles.orEmpty().filter { it.codec == "hevc" }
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
            capabilities.toDeviceProfile().codecProfiles.orEmpty().filter { it.codec == "h264" },
        )
    }

    @Test
    fun dolbyVisionProfile7() {
        fun unsupported(capabilities: PlayerCapabilities) =
            capabilities
                .toDeviceProfile()
                .codecProfiles
                .orEmpty()
                .first { it.codec == "hevc" }
                .applyConditions
                .single()
                .value
                .orEmpty()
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
                .orEmpty()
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
                .orEmpty()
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
                .orEmpty()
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
            MediaSourceInfo(
                protocol = MediaProtocol.FILE,
                type = MediaSourceType.DEFAULT,
                isRemote = false,
                readAtNativeFramerate = false,
                ignoreDts = false,
                ignoreIndex = false,
                genPtsInput = false,
                supportsTranscoding = true,
                supportsDirectStream = true,
                supportsDirectPlay = true,
                isInfiniteStream = false,
                requiresOpening = false,
                requiresClosing = false,
                requiresLooping = false,
                supportsProbing = true,
                transcodingSubProtocol = MediaStreamProtocol.HTTP,
                hasSegments = false,
                defaultAudioStreamIndex = 1,
                defaultSubtitleStreamIndex = -1,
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
        // Every reason of the SDK has its core twin.
        org.jellyfin.sdk.model.api.TranscodeReason.entries.forEach {
            assertEquals(it.serialName, reasonOf(it.serialName)?.name)
        }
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
        val withPicture =
            ChapterInfo(
                startPositionTicks = 900_000_000L,
                name = "Opening",
                imageDateModified = DateTime.MIN,
                imageTag = "tag",
            )
        assertEquals(
            Chapter("Opening", 90.seconds, Image("item", ImageType.Chapter, "tag", index = 2)),
            withPicture.toChapter("item", 2),
        )
        val bare = withPicture.copy(name = null, imageTag = null).toChapter("item", 0)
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
        fun segment(type: MediaSegmentType) =
            MediaSegmentDto(
                    id = java.util.UUID.randomUUID(),
                    itemId = java.util.UUID.randomUUID(),
                    type = type,
                    startTicks = 100_000_000L,
                    endTicks = 900_000_000L,
                )
                .toMediaSegment()
        assertEquals(
            MediaSegment(SegmentKind.Intro, 10.seconds, 90.seconds),
            segment(MediaSegmentType.INTRO),
        )
        assertEquals(SegmentKind.Recap, segment(MediaSegmentType.RECAP)?.kind)
        assertEquals(SegmentKind.Preview, segment(MediaSegmentType.PREVIEW)?.kind)
        assertEquals(SegmentKind.Credits, segment(MediaSegmentType.OUTRO)?.kind)
        assertEquals(SegmentKind.Ad, segment(MediaSegmentType.COMMERCIAL)?.kind)
        assertNull(segment(MediaSegmentType.UNKNOWN))
    }

    @Test
    fun trickplayGeometryAndSheetsComeFromTheServer() {
        val info =
            TrickplayInfoDto(
                width = 320,
                height = 180,
                tileWidth = 10,
                tileHeight = 10,
                thumbnailCount = 201,
                interval = 10_000,
                bandwidth = 0,
            )
        val trickplay = info.toTrickplay(Secret("a")) { "sheet$it" }
        assertEquals(10.seconds, trickplay.interval)
        assertEquals(listOf("sheet0", "sheet1", "sheet2"), trickplay.sheetUrls)
        assertEquals(TrickplayPicture("sheet2", 0, 0), trickplay.picture(200))
        assertEquals(TrickplayPicture("sheet0", 9 * 320, 9 * 180), trickplay.picture(99))
        assertEquals(
            listOf("sheet0"),
            info.copy(thumbnailCount = 100).toTrickplay(Secret("a")) { "sheet$it" }.sheetUrls,
        )
    }

    @Test
    fun sourceFacts() {
        val video =
            MediaStream(
                type = MediaStreamType.VIDEO,
                index = 0,
                codec = "hevc",
                profile = "Main",
                level = 120.0,
                bitRate = 7_100_000,
                realFrameRate = 24f,
                referenceFrameRate = 23.976f,
                bitDepth = 8,
                pixelFormat = "yuv420p",
                videoRangeType = VideoRangeType.SDR,
                colorSpace = "bt709",
                isInterlaced = false,
                isDefault = true,
                isForced = false,
                isHearingImpaired = false,
                isOriginal = false,
                isExternal = false,
                isTextSubtitleStream = false,
                supportsExternalStream = false,
            )
        val source =
            MediaSourceInfo(
                    protocol = MediaProtocol.FILE,
                    type = MediaSourceType.DEFAULT,
                    container = "mkv",
                    size = 2_970_000_000L,
                    bitrate = 7_700_000,
                    isRemote = false,
                    readAtNativeFramerate = false,
                    ignoreDts = false,
                    ignoreIndex = false,
                    genPtsInput = false,
                    supportsTranscoding = true,
                    supportsDirectStream = true,
                    supportsDirectPlay = true,
                    isInfiniteStream = false,
                    requiresOpening = false,
                    requiresClosing = false,
                    requiresLooping = false,
                    supportsProbing = true,
                    transcodingSubProtocol = MediaStreamProtocol.HTTP,
                    hasSegments = false,
                    mediaStreams = listOf(video),
                )
                .toSourceFacts()
        assertEquals(7_700_000, source.bitrate)
        assertEquals(2_970_000_000L, source.size)
        val facts = checkNotNull(source.video)
        assertEquals("hevc", facts.codec)
        assertEquals(120.0, facts.level)
        assertEquals(23.976f, facts.frameRate)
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
            MediaStream(
                    type = MediaStreamType.AUDIO,
                    index = 1,
                    codec = "eac3",
                    channels = 6,
                    bitRate = 640_000,
                    sampleRate = 48_000,
                    isInterlaced = false,
                    isDefault = true,
                    isForced = false,
                    isHearingImpaired = false,
                    isOriginal = false,
                    isExternal = false,
                    isTextSubtitleStream = false,
                    supportsExternalStream = false,
                )
                .toAudioTrack()
        assertEquals(
            Triple(6, 640_000, 48_000),
            Triple(track.channels, track.bitrate, track.sampleRate),
        )
    }

    private fun subtitle(method: SubtitleDeliveryMethod, url: String?) =
        MediaStream(
            type = MediaStreamType.SUBTITLE,
            index = 3,
            codec = "subrip",
            deliveryMethod = method,
            deliveryUrl = url,
            isInterlaced = false,
            isDefault = false,
            isForced = false,
            isHearingImpaired = false,
            isOriginal = false,
            isExternal = true,
            isTextSubtitleStream = true,
            supportsExternalStream = true,
        )
}
