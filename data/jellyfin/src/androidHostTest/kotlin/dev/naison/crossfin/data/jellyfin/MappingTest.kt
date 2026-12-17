package dev.naison.crossfin.data.jellyfin

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageType
import dev.naison.crossfin.core.ItemKind
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.SubtitleDelivery
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.exception.InvalidContentException
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.exception.SecureConnectionException
import org.jellyfin.sdk.api.client.exception.TimeoutException
import org.jellyfin.sdk.discovery.AddressCandidateHelper
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.jellyfin.sdk.model.api.VideoRangeType
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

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
        val candidates = AddressCandidateHelper("192.168.1.20").apply { addCommonCandidates() }.getCandidates()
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
        val title = BaseItemDto(
            id = id,
            type = BaseItemKind.MOVIE,
            name = "Film",
            productionYear = 2026,
            runTimeTicks = 600_000_000L,
            overview = "Summary",
            genres = listOf("Adventure", "Drama"),
            backdropImageTags = listOf("tag"),
        ).toFeaturedTitle()
        assertEquals(ItemKind.Movie, title.item.kind)
        assertEquals(2026, title.item.year)
        assertEquals(60.seconds, title.item.runtime)
        assertEquals("Summary", title.overview)
        assertEquals(listOf("Adventure", "Drama"), title.genres)
        assertEquals(Image(id.toString(), ImageType.Backdrop, "tag"), title.item.backdropImage)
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
        val external = subtitle(
            SubtitleDeliveryMethod.EXTERNAL,
            "/Videos/abc/def/Subtitles/3/0/Stream.srt?ApiKey=x",
        ).toSubtitleTrack(api)
        assertEquals(SubtitleDelivery.External, external.delivery)
        assertEquals("http://server.invalid:8096/Videos/abc/def/Subtitles/3/0/Stream.srt?ApiKey=x", external.url)
        assertEquals("srt", external.urlFormat)

        val burned = subtitle(SubtitleDeliveryMethod.ENCODE, null).toSubtitleTrack(api)
        assertEquals(SubtitleDelivery.BurnedIn, burned.delivery)
        assertNull(burned.url)
    }

    @Test
    fun profileDeclaresTextSubtitlesExternal() {
        val profile = PlayerCapabilities(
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
        ).toDeviceProfile()
        assertEquals(
            setOf("srt" to SubtitleDeliveryMethod.EXTERNAL, "vtt" to SubtitleDeliveryMethod.EXTERNAL, "pgssub" to SubtitleDeliveryMethod.EMBED),
            profile.subtitleProfiles.orEmpty().map { it.format to it.method }.toSet(),
        )
        val transcode = profile.transcodingProfiles.orEmpty().single()
        assertEquals("hevc,h264", transcode.videoCodec)
        assertEquals("aac,ac3,eac3", transcode.audioCodec)
        // HDR10 is playable, Dolby Vision without fallback is not.
        val range = profile.codecProfiles.orEmpty().first { it.codec == "hevc" }.applyConditions.single().value.orEmpty()
        assertEquals(false, "HDR10" in range.split('|'))
        assertEquals(true, "DOVI" in range.split('|'))
    }

    @Test
    fun accountStore() = runBlocking {
        val file = Files.createTempDirectory("store").resolve("test.preferences_pb").toFile()
        val store = AccountStore(PreferenceDataStoreFactory.create { file })
        val id = store.deviceId()
        assertEquals(id, store.deviceId())

        val a = StoredAccount("s", "Server", "http://a", "u1", "One", "t1")
        val b = a.copy(userId = "u2", userName = "Two", token = "t2")
        store.save(a)
        store.save(b)
        store.save(a.copy(token = "t3"))
        assertEquals(listOf(b, a.copy(token = "t3")), store.accounts.first())
        assertEquals("t3", store.last()?.token)
        store.remove(a)
        assertEquals(listOf(b), store.accounts.first())
        assertNull(store.last())
    }

    @Test
    fun unreadableAccountsCountAsNone() = runBlocking {
        val file = Files.createTempDirectory("store").resolve("test.preferences_pb").toFile()
        val prefs = PreferenceDataStoreFactory.create { file }
        prefs.edit { it[stringPreferencesKey("accounts")] = "not json" }
        assertEquals(emptyList(), AccountStore(prefs).accounts.first())
    }

    private fun subtitle(method: SubtitleDeliveryMethod, url: String?) = MediaStream(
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
