package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.AdvancedSettings
import dev.naison.crossfin.core.AudioSettings
import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.Passthrough
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.SoundOutput
import dev.naison.crossfin.core.VideoDecoder

// Codecs the server can put in an HLS transcode, MPEG-TS or MP4, as in jellyfin-androidtv.
private val HLS_VIDEO_CODECS = listOf("hevc", "h264")
private val HLS_AUDIO_CODECS = listOf("aac", "ac3", "eac3", "mp3")

// Subtitle formats of jellyfin-androidtv's "assDirectPlay" and "pgsDirectPlay".
private val ASS_SUBTITLES = setOf("ass", "ssa")
private val PGS_SUBTITLES = setOf("pgs", "pgssub")

/** The codecs of each passthrough setting, as jellyfin-androidtv's bitstream settings. */
private val PASSTHROUGH_CODECS =
    mapOf(
        Passthrough.DolbyDigital to setOf("ac3"),
        Passthrough.DolbyDigitalPlus to setOf("eac3"),
        Passthrough.Dts to setOf("dts", "dca"),
        Passthrough.TrueHd to setOf("truehd"),
    )

/**
 * "Sound output" Stereo: the codecs of jellyfin-androidtv's DOWNMIX_TO_STEREO, none of which Media3
 * passes through.
 */
private val STEREO_CODECS = setOf("aac", "mp2", "mp3")

/**
 * These capabilities with the settings of Settings › Advanced but "HDR formats", and "Sound output"
 * ([audio]), as jellyfin-androidtv's createDeviceProfile:
 * - "ASS subtitles" on adds ASS and SSA to the formats read as a file or in the stream; "PGS
 *   subtitles" off takes PGS out, so that the server draws it into the video.
 * - "H.264 level", "HEVC level": the highest level of every profile of the codec, in place of what
 *   the decoders report.
 * - "Software decoding" off: the video formats of the hardware decoders
 *   ([PlayerCapabilities.hardwareVideo]).
 * - A passthrough setting On lists its codecs, Off takes them out, so that the server converts
 *   them; Auto keeps what the TV decodes or takes as passthrough.
 * - Stereo: AAC, MP2 and MP3 on 2 channels at most; the server converts the rest.
 */
internal fun PlayerCapabilities.following(
    advanced: AdvancedSettings,
    audio: AudioSettings,
): PlayerCapabilities {
    val video = hardwareVideo?.takeUnless { advanced.softwareDecoding }
    val decoders =
        (video?.videoDecoders ?: videoDecoders).mapValues { (codec, decoder) ->
            when (codec) {
                "h264" -> decoder.atLevel(advanced.h264Level)
                // The server's HEVC unit is level × 30.
                "hevc" -> decoder.atLevel(advanced.hevcLevel?.times(3))
                else -> decoder
            }
        }
    val sound =
        when (audio.soundOutput) {
            SoundOutput.Stereo -> audioCodecs intersect STEREO_CODECS
            SoundOutput.Passthrough ->
                PASSTHROUGH_CODECS.entries.fold(audioCodecs) { codecs, (format, names) ->
                    when (advanced.passthrough[format]) {
                        HdrChoice.On -> codecs + names
                        HdrChoice.Off -> codecs - names
                        HdrChoice.Auto,
                        null -> codecs
                    }
                }
        }
    return copy(
        videoCodecs = video?.videoCodecs ?: videoCodecs,
        hdrFormats = video?.hdrFormats ?: hdrFormats,
        maxWidth = video?.maxWidth ?: maxWidth,
        maxHeight = video?.maxHeight ?: maxHeight,
        videoDecoders = decoders,
        dolbyVisionProfile7 = video?.dolbyVisionProfile7 ?: dolbyVisionProfile7,
        audioCodecs = sound,
        maxAudioChannels =
            if (audio.soundOutput == SoundOutput.Stereo) minOf(2, maxAudioChannels)
            else maxAudioChannels,
        externalSubtitleFormats =
            if (advanced.assSubtitles) externalSubtitleFormats + ASS_SUBTITLES
            else externalSubtitleFormats,
        embeddedSubtitleFormats =
            embeddedSubtitleFormats
                .let { if (advanced.assSubtitles) it + ASS_SUBTITLES else it }
                .let { if (advanced.pgsSubtitles) it else it - PGS_SUBTITLES },
    )
}

/** [level], in the server's unit, for every profile; null keeps what the decoders report. */
private fun VideoDecoder.atLevel(level: Int?) =
    if (level == null) this else copy(maxLevels = profiles.associateWith { level })

/**
 * Whether the TV plays a range type. Each line of "HDR formats" ([hdr]) is what the decoders report
 * on Auto, and forced on or off otherwise. HDR10+ is HDR10 with dynamic metadata, which a decoder
 * without HDR10+ ignores: on Auto it plays where HDR10 plays. Dolby Vision 8 has an HDR10 or HDR10+
 * base: on Auto it plays where that base plays. Off for a Dolby Vision profile makes the server
 * convert it, so that the TV's Dolby Vision decoder is not used.
 */
private fun VideoRangeType.isPlayable(
    formats: Set<HdrFormat>,
    dolbyVisionProfile7: Boolean,
    hdr: Map<HdrSetting, HdrChoice>,
): Boolean {
    fun line(setting: HdrSetting, auto: Boolean) =
        when (hdr[setting]) {
            HdrChoice.On -> true
            HdrChoice.Off -> false
            HdrChoice.Auto,
            null -> auto
        }
    val dolbyVision = HdrFormat.DolbyVision in formats
    val hdr10 = line(HdrSetting.Hdr10, HdrFormat.Hdr10 in formats)
    val hdr10Plus = line(HdrSetting.Hdr10Plus, HdrFormat.Hdr10Plus in formats || hdr10)
    return when (this) {
        VideoRangeType.Unknown,
        VideoRangeType.SDR,
        VideoRangeType.DOVIWithSDR -> true
        VideoRangeType.HDR10 -> hdr10
        VideoRangeType.HDR10Plus -> hdr10Plus
        VideoRangeType.HLG -> HdrFormat.Hlg in formats
        VideoRangeType.DOVI -> line(HdrSetting.DolbyVision5, dolbyVision)
        VideoRangeType.DOVIWithEL,
        VideoRangeType.DOVIWithELHDR10Plus ->
            line(HdrSetting.DolbyVision7, dolbyVision && dolbyVisionProfile7)
        VideoRangeType.DOVIWithHDR10 -> line(HdrSetting.DolbyVision8, dolbyVision || hdr10)
        VideoRangeType.DOVIWithHLG -> dolbyVision || HdrFormat.Hlg in formats
        VideoRangeType.DOVIWithHDR10Plus -> line(HdrSetting.DolbyVision8, dolbyVision || hdr10Plus)
        VideoRangeType.DOVIInvalid -> false
    }
}

// The values of the device profile, as the server writes them (DlnaProfileType, CodecType,
// ProfileConditionType, ProfileConditionValue).
private const val VIDEO = "Video"
private const val VIDEO_AUDIO = "VideoAudio"
private const val RANGE_TYPE = "VideoRangeType"

private fun atMost(property: String, value: Int) =
    ProfileCondition("LessThanEqual", property, value.toString())

/** [hdr]: the lines of "HDR formats" not on Auto. */
internal fun PlayerCapabilities.toDeviceProfile(
    hdr: Map<HdrSetting, HdrChoice> = emptyMap(),
): DeviceProfile {
    val codecProfiles = buildList {
        add(CodecProfile(VIDEO, listOf(atMost("Width", maxWidth), atMost("Height", maxHeight))))
        add(CodecProfile(VIDEO_AUDIO, listOf(atMost("AudioChannels", maxAudioChannels))))

        // Per codec, as jellyfin-androidtv's deviceProfile.kt: allowed profiles, the highest level
        // of each profile (applied only to streams of that profile), and the largest picture.
        for ((codec, decoder) in videoDecoders) {
            if (decoder.profiles.isNotEmpty()) {
                val profiles = decoder.profiles.joinToString("|")
                add(
                    CodecProfile(
                        VIDEO,
                        listOf(ProfileCondition("EqualsAny", "VideoProfile", profiles)),
                        codec = codec,
                    ),
                )
            }
            for ((profile, level) in decoder.maxLevels) {
                add(
                    CodecProfile(
                        VIDEO,
                        listOf(atMost("VideoLevel", level)),
                        listOf(ProfileCondition("Equals", "VideoProfile", profile)),
                        codec,
                    ),
                )
            }
            add(
                CodecProfile(
                    VIDEO,
                    listOf(atMost("Width", decoder.maxWidth), atMost("Height", decoder.maxHeight)),
                    codec = codec,
                ),
            )
        }

        // Same construction as jellyfin-androidtv: the profile only applies to the unsupported
        // range types, and the server reads the NotEquals value to build a transcode that maps
        // them to a supported range.
        val unsupported =
            VideoRangeType.entries
                .filterNot { it.isPlayable(hdrFormats, dolbyVisionProfile7, hdr) }
                .joinToString("|") { it.name }
        if (unsupported.isNotEmpty()) {
            for (hdrCodec in listOf("hevc", "av1")) {
                add(
                    CodecProfile(
                        VIDEO,
                        listOf(ProfileCondition("NotEquals", RANGE_TYPE, unsupported)),
                        listOf(ProfileCondition("EqualsAny", RANGE_TYPE, unsupported)),
                        hdrCodec,
                    ),
                )
            }
        }
    }
    return DeviceProfile(
        name = CLIENT_NAME,
        maxStreamingBitrate = maxBitrate,
        maxStaticBitrate = maxBitrate,
        directPlayProfiles =
            listOf(
                DirectPlayProfile(
                    container = containers.joinToString(","),
                    audioCodec = audioCodecs.joinToString(","),
                    videoCodec = videoCodecs.joinToString(","),
                    type = VIDEO,
                ),
            ),
        transcodingProfiles =
            listOf(
                TranscodingProfile(
                    container = hlsContainer,
                    type = VIDEO,
                    videoCodec = HLS_VIDEO_CODECS.filter { it in videoCodecs }.joinToString(","),
                    audioCodec = HLS_AUDIO_CODECS.filter { it in audioCodecs }.joinToString(","),
                    protocol = "hls",
                ),
            ),
        codecProfiles = codecProfiles,
        // Text subtitles as separate files, so the server never draws them into the video.
        subtitleProfiles =
            externalSubtitleFormats.map { SubtitleProfile(it, SubtitleMethod.EXTERNAL) } +
                embeddedSubtitleFormats.map { SubtitleProfile(it, SubtitleMethod.EMBED) },
    )
}
