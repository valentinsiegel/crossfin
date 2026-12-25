package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.AdvancedSettings
import dev.naison.crossfin.core.AudioSettings
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.Passthrough
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.SoundOutput
import dev.naison.crossfin.core.VideoCapabilities
import dev.naison.crossfin.core.VideoDecoder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jellyfin.sdk.model.api.DeviceProfile
import org.jellyfin.sdk.model.api.ProfileConditionValue
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod

/** The device profile per setting of Settings › Advanced and "Sound output" ([following]). */
class AdvancedProfileTest {
    private val capabilities =
        PlayerCapabilities(
            containers = setOf("mkv"),
            videoCodecs = setOf("h264", "hevc", "vp9"),
            audioCodecs = setOf("aac", "mp3", "ac3", "eac3", "flac"),
            hdrFormats = setOf(HdrFormat.Hdr10),
            maxWidth = 3840,
            maxHeight = 2160,
            maxAudioChannels = 8,
            maxBitrate = 120_000_000,
            externalSubtitleFormats = setOf("srt"),
            embeddedSubtitleFormats = setOf("srt", "pgssub", "pgs"),
            videoDecoders =
                mapOf(
                    "h264" to
                        VideoDecoder(
                            setOf("high", "main"),
                            mapOf("high" to 51, "main" to 51),
                            3840,
                            2160,
                        ),
                    "hevc" to
                        VideoDecoder(
                            setOf("main", "main 10"),
                            mapOf("main" to 153, "main 10" to 153),
                            3840,
                            2160,
                        ),
                ),
            hardwareVideo =
                VideoCapabilities(
                    videoCodecs = setOf("h264", "hevc"),
                    hdrFormats = setOf(HdrFormat.Hdr10),
                    maxWidth = 1920,
                    maxHeight = 1080,
                    videoDecoders =
                        mapOf(
                            "h264" to VideoDecoder(setOf("high"), mapOf("high" to 42), 1920, 1080),
                        ),
                    dolbyVisionProfile7 = false,
                ),
        )

    private fun profile(
        advanced: AdvancedSettings = AdvancedSettings(),
        audio: AudioSettings = AudioSettings(),
    ) = capabilities.following(advanced, audio).toDeviceProfile()

    private fun DeviceProfile.subtitles() =
        subtitleProfiles.orEmpty().map { it.format to it.method }.toSet()

    private fun DeviceProfile.audio() =
        directPlayProfiles.orEmpty().single().audioCodec.orEmpty().split(',').toSet()

    /** The highest level per profile of [codec]: "main" to "41". */
    private fun DeviceProfile.levels(codec: String) =
        codecProfiles
            .orEmpty()
            .filter { it.codec == codec }
            .flatMap { profile ->
                profile.conditions
                    .filter { it.property == ProfileConditionValue.VIDEO_LEVEL }
                    .map { profile.applyConditions.single().value to it.value }
            }
            .toSet()

    @Test
    fun theDefaultsKeepWhatTheTvReports() {
        assertEquals(capabilities, capabilities.following(AdvancedSettings(), AudioSettings()))
    }

    @Test
    fun assSubtitles() {
        val ass =
            setOf("ass", "ssa").flatMap {
                listOf(it to SubtitleDeliveryMethod.EXTERNAL, it to SubtitleDeliveryMethod.EMBED)
            }
        assertTrue(ass.none { it in profile().subtitles() })
        val on = profile(AdvancedSettings(assSubtitles = true)).subtitles()
        assertTrue(on.containsAll(ass), "$on")
    }

    @Test
    fun pgsSubtitlesOffLeavesThemToTheServer() {
        assertTrue("pgssub" to SubtitleDeliveryMethod.EMBED in profile().subtitles())
        val off = profile(AdvancedSettings(pgsSubtitles = false)).subtitles()
        assertEquals(
            setOf("srt" to SubtitleDeliveryMethod.EXTERNAL, "srt" to SubtitleDeliveryMethod.EMBED),
            off,
        )
    }

    @Test
    fun levelsReplaceWhatTheDecodersReport() {
        assertEquals(setOf("high" to "51", "main" to "51"), profile().levels("h264"))
        assertEquals(
            setOf("high" to "41", "main" to "41"),
            profile(AdvancedSettings(h264Level = 41)).levels("h264"),
        )
        // HEVC: the setting is level × 10, the server's unit level × 30.
        assertEquals(
            setOf("main" to "123", "main 10" to "123"),
            profile(AdvancedSettings(hevcLevel = 41)).levels("hevc"),
        )
        assertEquals(
            setOf("main" to "153", "main 10" to "153"),
            profile(AdvancedSettings(h264Level = 40)).levels("hevc"),
        )
    }

    @Test
    fun softwareDecodingOffKeepsTheHardwareDecoders() {
        val off =
            capabilities.following(AdvancedSettings(softwareDecoding = false), AudioSettings())
        assertEquals(setOf("h264", "hevc"), off.videoCodecs)
        assertEquals(1920 to 1080, off.maxWidth to off.maxHeight)
        assertEquals(setOf("high" to "42"), off.toDeviceProfile().levels("h264"))
        assertEquals(false, off.dolbyVisionProfile7)
        // Without software decoders, the TV's list is the same.
        val same = capabilities.copy(hardwareVideo = null)
        assertEquals(
            same,
            same.following(AdvancedSettings(softwareDecoding = false), AudioSettings()),
        )
    }

    @Test
    fun passthroughForcedOnOrOff() {
        val forced =
            AdvancedSettings(
                passthrough =
                    mapOf(
                        Passthrough.DolbyDigital to HdrChoice.Off,
                        Passthrough.Dts to HdrChoice.On,
                        Passthrough.TrueHd to HdrChoice.On,
                        Passthrough.DolbyDigitalPlus to HdrChoice.Auto,
                    ),
            )
        val profile = profile(forced)
        assertEquals(setOf("aac", "mp3", "eac3", "flac", "dts", "dca", "truehd"), profile.audio())
        // A format turned off is no target of a conversion either.
        assertEquals("aac,eac3,mp3", profile.transcodingProfiles.orEmpty().single().audioCodec)
    }

    @Test
    fun stereoPlaysTwoChannelsOfAacMp2OrMp3() {
        val stereo = AudioSettings(soundOutput = SoundOutput.Stereo)
        val capabilities =
            capabilities.following(
                AdvancedSettings(passthrough = mapOf(Passthrough.Dts to HdrChoice.On)),
                stereo,
            )
        assertEquals(2, capabilities.maxAudioChannels)
        val profile = capabilities.toDeviceProfile()
        assertEquals(setOf("aac", "mp3"), profile.audio())
        assertEquals("aac,mp3", profile.transcodingProfiles.orEmpty().single().audioCodec)
        val channels =
            profile.codecProfiles
                .orEmpty()
                .flatMap { it.conditions }
                .single { it.property == ProfileConditionValue.AUDIO_CHANNELS }
        assertEquals("2", channels.value)
    }
}
