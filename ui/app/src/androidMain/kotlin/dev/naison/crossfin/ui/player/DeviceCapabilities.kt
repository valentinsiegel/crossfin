package dev.naison.crossfin.ui.player

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.AudioFormat
import android.media.MediaCodecInfo
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaCodecList
import android.os.Build
import android.view.Display
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioCapabilities
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.PlayerCapabilities

/*
 * What this TV plays, built as jellyfin-androidtv builds its device profile (util/profile/
 * deviceProfile.kt, MediaCodecQuery.kt, HevcCodecCapabilities.kt, audioPassthrough.kt), with the
 * defaults of PlaybackDefaults. Unlike jellyfin-androidtv, which plays more with FFmpeg, a codec is
 * listed only when the TV has a decoder for it (or takes it as passthrough, for sound).
 */

/** Containers of jellyfin-androidtv's direct play profile, without asf and wmv, which Media3 cannot read. */
private val CONTAINERS = setOf("hls", "m4v", "mkv", "mov", "mp4", "ogm", "ogv", "ts", "vob", "webm", "xvid")

/** Jellyfin codec names of jellyfin-androidtv's direct play profile, and the decoder each needs. */
private val VIDEO = mapOf(
    "h264" to MimeTypes.VIDEO_H264,
    "hevc" to MimeTypes.VIDEO_H265,
    "av1" to MimeTypes.VIDEO_AV1,
    "vp8" to MimeTypes.VIDEO_VP8,
    "vp9" to MimeTypes.VIDEO_VP9,
    "mpeg2video" to MimeTypes.VIDEO_MPEG2,
    "vc1" to MimeTypes.VIDEO_VC1,
)

private val AUDIO = mapOf(
    "aac" to MimeTypes.AUDIO_AAC,
    "aac_latm" to MimeTypes.AUDIO_AAC,
    "ac3" to MimeTypes.AUDIO_AC3,
    "alac" to MimeTypes.AUDIO_ALAC,
    "dca" to MimeTypes.AUDIO_DTS,
    "dts" to MimeTypes.AUDIO_DTS,
    "eac3" to MimeTypes.AUDIO_E_AC3,
    "flac" to MimeTypes.AUDIO_FLAC,
    "mlp" to MimeTypes.AUDIO_TRUEHD,
    "mp2" to MimeTypes.AUDIO_MPEG_L2,
    "mp3" to MimeTypes.AUDIO_MPEG,
    "opus" to MimeTypes.AUDIO_OPUS,
    "truehd" to MimeTypes.AUDIO_TRUEHD,
    "vorbis" to MimeTypes.AUDIO_VORBIS,
)

/** Raw PCM: Media3 plays it without a decoder. */
private val PCM = setOf("pcm_alaw", "pcm_mulaw", "pcm_s16le", "pcm_s20le", "pcm_s24le")

/** jellyfin-androidtv's subtitle profile: text formats as files or in the stream, picture formats in the stream. */
private val TEXT_SUBTITLES = setOf("vtt", "webvtt", "srt", "subrip", "ttml")
private val PICTURE_SUBTITLES = setOf("dvbsub", "dvdsub", "idx")
private val PGS = setOf("pgs", "pgssub")

internal fun deviceCapabilities(context: Context): PlayerCapabilities {
    val decoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        .filter { !it.isEncoder && (PlaybackDefaults.SOFTWARE_DECODING || !it.isSoftware) }
    fun has(mime: String) = decoders.any { info -> info.supportedTypes.any { it.equals(mime, ignoreCase = true) } }
    fun has(mime: String, profile: Int, level: Int) = decoders.any { info ->
        info.capabilitiesOrNull(mime)?.profileLevels?.any { it.profile == profile && it.level >= level } == true
    }

    val video = VIDEO.filterValues(::has).keys
    val passthrough = passthroughCheck(context)
    val audio = AUDIO.filterValues { has(it) || passthrough(it) }.keys + PCM

    // HDR: what the decoders take (HevcCodecCapabilities) and the screen shows ("HDR formats": Auto).
    val screen = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        ?.hdrCapabilities?.supportedHdrTypes?.toSet().orEmpty()
    val level4 = CodecProfileLevel.HEVCMainTierLevel4
    val hdr = buildSet {
        if (has(MimeTypes.VIDEO_H265, CodecProfileLevel.HEVCProfileMain10HDR10, level4) && Display.HdrCapabilities.HDR_TYPE_HDR10 in screen) {
            add(HdrFormat.Hdr10)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            has(MimeTypes.VIDEO_H265, CodecProfileLevel.HEVCProfileMain10HDR10Plus, level4) &&
            Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS in screen
        ) {
            add(HdrFormat.Hdr10Plus)
        }
        if (has(MimeTypes.VIDEO_DOLBY_VISION) && Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION in screen) add(HdrFormat.DolbyVision)
        if (Display.HdrCapabilities.HDR_TYPE_HLG in screen) add(HdrFormat.Hlg)
    }

    // The largest picture of the H.264 and HEVC decoders, hardware first (MediaCodecQuery.getMaxResolution).
    val sizes = decoders.mapNotNull { info ->
        val caps = listOf(MimeTypes.VIDEO_H264, MimeTypes.VIDEO_H265).firstNotNullOfOrNull { info.capabilitiesOrNull(it)?.videoCapabilities }
        caps?.let { Triple(info.isSoftware, it.supportedWidths.upper, it.supportedHeights.upper) }
    }
    val best = sizes.filter { !it.first }.ifEmpty { sizes }
    return PlayerCapabilities(
        containers = CONTAINERS,
        videoCodecs = video,
        audioCodecs = audio,
        hdrFormats = hdr,
        maxWidth = best.maxOfOrNull { it.second } ?: 1920,
        maxHeight = best.maxOfOrNull { it.third } ?: 1080,
        maxAudioChannels = PlaybackDefaults.MAX_AUDIO_CHANNELS,
        maxBitrate = PlaybackDefaults.MAX_BITRATE,
        externalSubtitleFormats = TEXT_SUBTITLES,
        embeddedSubtitleFormats = TEXT_SUBTITLES + PICTURE_SUBTITLES + if (PlaybackDefaults.PGS_SUBTITLES) PGS else emptySet(),
    )
}

private val MediaCodecInfo.isSoftware: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isSoftwareOnly

private fun MediaCodecInfo.capabilitiesOrNull(mime: String): MediaCodecInfo.CodecCapabilities? =
    if (supportedTypes.none { it.equals(mime, ignoreCase = true) }) null
    else try {
        getCapabilitiesForType(mime)
    } catch (_: IllegalArgumentException) {
        null
    }

/** Passthrough to the sound system, as jellyfin-androidtv's isPassthroughAudioAvailable ("Auto" of the four passthrough settings). */
@OptIn(UnstableApi::class)
private fun passthroughCheck(context: Context): (String) -> Boolean {
    val attributes = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build()
    val capabilities = AudioCapabilities.getCapabilities(context, attributes, null, listOf(AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.CHANNEL_OUT_5POINT1))
    return { mime ->
        val format = Format.Builder().setSampleMimeType(mime).setChannelCount(2).setSampleRate(Format.NO_VALUE).build()
        capabilities.isPassthroughPlaybackSupported(format, attributes)
    }
}
