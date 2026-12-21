package dev.naison.crossfin.data.jellyfin

import dev.naison.crossfin.core.HdrFormat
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

/** HDR10+ is HDR10 with dynamic metadata, which a decoder without HDR10+ ignores: it plays where HDR10 plays. */
private fun VideoRangeType.isPlayable(hdr: Set<HdrFormat>, dolbyVisionProfile7: Boolean): Boolean {
    val dolbyVision = HdrFormat.DolbyVision in hdr
    val hdr10Plus = HdrFormat.Hdr10Plus in hdr || HdrFormat.Hdr10 in hdr
    return when (this) {
        VideoRangeType.UNKNOWN, VideoRangeType.SDR, VideoRangeType.DOVI_WITH_SDR -> true
        VideoRangeType.HDR10 -> HdrFormat.Hdr10 in hdr
        VideoRangeType.HDR10_PLUS -> hdr10Plus
        VideoRangeType.HLG -> HdrFormat.Hlg in hdr
        VideoRangeType.DOVI -> dolbyVision
        VideoRangeType.DOVI_WITH_EL, VideoRangeType.DOVI_WITH_ELHDR10_PLUS -> dolbyVision && dolbyVisionProfile7
        VideoRangeType.DOVI_WITH_HDR10 -> dolbyVision || HdrFormat.Hdr10 in hdr
        VideoRangeType.DOVI_WITH_HLG -> dolbyVision || HdrFormat.Hlg in hdr
        VideoRangeType.DOVI_WITH_HDR10_PLUS -> dolbyVision || hdr10Plus
        VideoRangeType.DOVI_INVALID -> false
    }
}

internal fun PlayerCapabilities.toDeviceProfile(): DeviceProfile = buildDeviceProfile {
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
    val unsupported = VideoRangeType.entries.filterNot { it.isPlayable(hdrFormats, dolbyVisionProfile7) }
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
