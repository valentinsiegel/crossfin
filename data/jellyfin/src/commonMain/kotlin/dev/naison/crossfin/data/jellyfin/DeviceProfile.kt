package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.HdrChoice
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.HdrSetting
import dev.naison.crossfin.core.PlayerCapabilities
import org.jellyfin.sdk.model.api.CodecType
import org.jellyfin.sdk.model.api.DeviceProfile
import org.jellyfin.sdk.model.api.DlnaProfileType
import org.jellyfin.sdk.model.api.EncodingContext
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.ProfileConditionValue
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.jellyfin.sdk.model.api.VideoRangeType
import org.jellyfin.sdk.model.deviceprofile.buildDeviceProfile

// Codecs the server can put in an HLS MPEG-TS transcode, as in jellyfin-androidtv.
private val hlsVideoCodecs = listOf("hevc", "h264")
private val hlsAudioCodecs = listOf("aac", "ac3", "eac3", "mp3")

/**
 * Whether the TV plays a range type. Each line of "HDR formats" ([hdr]) is what the decoders report on Auto, and
 * forced on or off otherwise. HDR10+ is HDR10 with dynamic metadata, which a decoder without HDR10+ ignores: on Auto
 * it plays where HDR10 plays. Dolby Vision 8 has an HDR10 or HDR10+ base: on Auto it plays where that base plays.
 * Off for a Dolby Vision profile makes the server convert it, so that the TV's Dolby Vision decoder is not used.
 */
private fun VideoRangeType.isPlayable(formats: Set<HdrFormat>, dolbyVisionProfile7: Boolean, hdr: Map<HdrSetting, HdrChoice>): Boolean {
    fun line(setting: HdrSetting, auto: Boolean) = when (hdr[setting]) {
        HdrChoice.On -> true
        HdrChoice.Off -> false
        HdrChoice.Auto, null -> auto
    }
    val dolbyVision = HdrFormat.DolbyVision in formats
    val hdr10 = line(HdrSetting.Hdr10, HdrFormat.Hdr10 in formats)
    val hdr10Plus = line(HdrSetting.Hdr10Plus, HdrFormat.Hdr10Plus in formats || hdr10)
    return when (this) {
        VideoRangeType.UNKNOWN, VideoRangeType.SDR, VideoRangeType.DOVI_WITH_SDR -> true
        VideoRangeType.HDR10 -> hdr10
        VideoRangeType.HDR10_PLUS -> hdr10Plus
        VideoRangeType.HLG -> HdrFormat.Hlg in formats
        VideoRangeType.DOVI -> line(HdrSetting.DolbyVision5, dolbyVision)
        VideoRangeType.DOVI_WITH_EL, VideoRangeType.DOVI_WITH_ELHDR10_PLUS -> line(HdrSetting.DolbyVision7, dolbyVision && dolbyVisionProfile7)
        VideoRangeType.DOVI_WITH_HDR10 -> line(HdrSetting.DolbyVision8, dolbyVision || hdr10)
        VideoRangeType.DOVI_WITH_HLG -> dolbyVision || HdrFormat.Hlg in formats
        VideoRangeType.DOVI_WITH_HDR10_PLUS -> line(HdrSetting.DolbyVision8, dolbyVision || hdr10Plus)
        VideoRangeType.DOVI_INVALID -> false
    }
}

/** [hdr]: the lines of "HDR formats" not on Auto. */
internal fun PlayerCapabilities.toDeviceProfile(hdr: Map<HdrSetting, HdrChoice> = emptyMap()): DeviceProfile = buildDeviceProfile {
    name = "Crossfin"
    maxStaticBitrate = maxBitrate
    maxStreamingBitrate = maxBitrate

    transcodingProfile {
        type = DlnaProfileType.VIDEO
        context = EncodingContext.STREAMING
        container = "ts"
        protocol = MediaStreamProtocol.HLS
        videoCodec(*hlsVideoCodecs.filter { it in videoCodecs }.toTypedArray())
        audioCodec(*hlsAudioCodecs.filter { it in audioCodecs }.toTypedArray())
    }

    directPlayProfile {
        type = DlnaProfileType.VIDEO
        container(*containers.toTypedArray())
        videoCodec(*videoCodecs.toTypedArray())
        audioCodec(*audioCodecs.toTypedArray())
    }

    codecProfile {
        type = CodecType.VIDEO
        conditions {
            ProfileConditionValue.WIDTH lowerThanOrEquals maxWidth
            ProfileConditionValue.HEIGHT lowerThanOrEquals maxHeight
        }
    }

    codecProfile {
        type = CodecType.VIDEO_AUDIO
        conditions { ProfileConditionValue.AUDIO_CHANNELS lowerThanOrEquals maxAudioChannels }
    }

    // Per codec, as jellyfin-androidtv's deviceProfile.kt: allowed profiles, the highest level of each profile
    // (applied only to streams of that profile), and the largest picture.
    for ((codec, decoder) in videoDecoders) {
        if (decoder.profiles.isNotEmpty()) codecProfile {
            type = CodecType.VIDEO
            this.codec = codec
            conditions { ProfileConditionValue.VIDEO_PROFILE inCollection decoder.profiles.toList() }
        }
        for ((profile, level) in decoder.maxLevels) codecProfile {
            type = CodecType.VIDEO
            this.codec = codec
            conditions { ProfileConditionValue.VIDEO_LEVEL lowerThanOrEquals level }
            applyConditions { ProfileConditionValue.VIDEO_PROFILE equals profile }
        }
        codecProfile {
            type = CodecType.VIDEO
            this.codec = codec
            conditions {
                ProfileConditionValue.WIDTH lowerThanOrEquals decoder.maxWidth
                ProfileConditionValue.HEIGHT lowerThanOrEquals decoder.maxHeight
            }
        }
    }

    // Same construction as jellyfin-androidtv: the profile only applies to the unsupported range types, and the
    // server reads the notEquals value to build a transcode that maps them to a supported range.
    val unsupported = VideoRangeType.entries.filterNot { it.isPlayable(hdrFormats, dolbyVisionProfile7, hdr) }
    if (unsupported.isNotEmpty()) {
        for (hdrCodec in listOf("hevc", "av1")) codecProfile {
            type = CodecType.VIDEO
            codec = hdrCodec
            conditions {
                ProfileConditionValue.VIDEO_RANGE_TYPE notEquals unsupported.joinToString("|") { it.serialName }
            }
            applyConditions {
                ProfileConditionValue.VIDEO_RANGE_TYPE inCollection unsupported.map { it.serialName }
            }
        }
    }

    // Text subtitles as separate files, so the server never draws them into the video.
    externalSubtitleFormats.forEach { subtitleProfile(it, SubtitleDeliveryMethod.EXTERNAL) }
    embeddedSubtitleFormats.forEach { subtitleProfile(it, SubtitleDeliveryMethod.EMBED) }
}
