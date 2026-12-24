@file:OptIn(UnstableApi::class)

package dev.naison.crossfin.ui.player

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodecInfo
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaCodecList
import android.os.Build
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import androidx.media3.exoplayer.audio.AudioCapabilities
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.VideoCapabilities
import dev.naison.crossfin.core.VideoDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async

/*
 * What this TV plays, built as jellyfin-androidtv builds its device profile (util/profile/
 * deviceProfile.kt, MediaCodecQuery.kt, HevcCodecCapabilities.kt, audioPassthrough.kt). A video codec is
 * listed only when the TV has a decoder for it; the hardware decoders alone are read too, for "Software
 * decoding" off. A sound codec is listed when the TV decodes it, takes it as passthrough, or the app's FFmpeg
 * library decodes it (MediaCodecCapabilitiesTest.hasAudioDecoder); unlike jellyfin-androidtv, which lists some
 * sound codecs without asking, every one is asked. The settings of Settings › Advanced and "Sound output" are
 * applied by the data layer for each playback.
 */

/**
 * Containers of jellyfin-androidtv's direct play profile that Media3 1.11.1 reads with a video
 * track: without asf and wmv (no extractor), ogm and ogv (its Ogg extractor has no video); with avi
 * (AviExtractor).
 */
private val CONTAINERS =
    setOf("avi", "hls", "m4v", "mkv", "mov", "mp4", "ts", "vob", "webm", "xvid")

/** Jellyfin codec names of jellyfin-androidtv's direct play profile, and the decoder each needs. */
private val VIDEO =
    mapOf(
        "h264" to MimeTypes.VIDEO_H264,
        "hevc" to MimeTypes.VIDEO_H265,
        "av1" to MimeTypes.VIDEO_AV1,
        "vp8" to MimeTypes.VIDEO_VP8,
        "vp9" to MimeTypes.VIDEO_VP9,
        "mpeg2video" to MimeTypes.VIDEO_MPEG2,
        "vc1" to MimeTypes.VIDEO_VC1,
    )

private val AUDIO =
    mapOf(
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

/**
 * jellyfin-androidtv's subtitle profile: text formats as files or in the stream, picture formats in
 * the stream.
 */
private val TEXT_SUBTITLES = setOf("vtt", "webvtt", "srt", "subrip", "ttml")
private val PICTURE_SUBTITLES = setOf("dvbsub", "dvdsub", "idx")
private val PGS = setOf("pgs", "pgssub")

/** Read once per process, off the main thread. */
private var loaded: Deferred<PlayerCapabilities>? = null

/**
 * Starts reading what this TV plays, when the app starts, so that the player does not wait for it.
 */
fun preloadCapabilities(context: Context) {
    capabilitiesOf(context)
}

internal fun capabilitiesOf(context: Context): Deferred<PlayerCapabilities> =
    synchronized(CONTAINERS) {
        loaded
            ?: CoroutineScope(Dispatchers.Default)
                .async {
                    try {
                        deviceCapabilities(context.applicationContext)
                    } catch (e: RuntimeException) {
                        Log.w(
                            "CrossfinPlayer",
                            "decoder scan failed, minimum TV formats used: ${e.javaClass.simpleName}",
                        )
                        MINIMUM
                    }
                }
                .also { loaded = it }
    }

/**
 * What every Android TV must decode (Android 11 CDD 2.3.2, 5.1/T-0-1, 5.3.1/T-1-1, 5.3.4/T-1-3,
 * 5.3.6/T-1-1): AAC, MPEG-2, H.264 up to High Profile Level 4.2 and VP8, in 1080p. For when the
 * decoders cannot be read.
 */
private val MINIMUM =
    PlayerCapabilities(
        containers = CONTAINERS,
        videoCodecs = setOf("h264", "mpeg2video", "vp8"),
        audioCodecs = setOf("aac") + PCM,
        hdrFormats = emptySet(),
        maxWidth = 1920,
        maxHeight = 1080,
        maxAudioChannels = 2,
        maxBitrate = PlaybackDefaults.MAX_BITRATE,
        externalSubtitleFormats = TEXT_SUBTITLES,
        embeddedSubtitleFormats = TEXT_SUBTITLES,
        videoDecoders =
            mapOf(
                "h264" to
                    VideoDecoder(
                        setOf("high", "main", "baseline", "constrained baseline"),
                        mapOf(
                            "high" to 42,
                            "main" to 42,
                            "baseline" to 42,
                            "constrained baseline" to 42,
                        ),
                        1920,
                        1080,
                    ),
            ),
        dolbyVisionProfile7 = false,
    )

private fun deviceCapabilities(context: Context): PlayerCapabilities {
    val decoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder }
    val passthrough = passthroughCheck(context)
    // FfmpegLibrary answers false when its native library does not load. "Software decoding" is for
    // video only: the
    // TV's sound decoders are mostly software ones, and the player always has FFmpeg.
    val audio =
        AUDIO.filterValues {
                decoders.has(it) || passthrough(it) || FfmpegLibrary.supportsFormat(it)
            }
            .keys + PCM
    val video = videoCapabilities(decoders)
    val hardware = videoCapabilities(decoders.filter { !it.isSoftware })
    return PlayerCapabilities(
        containers = CONTAINERS,
        videoCodecs = video.videoCodecs,
        audioCodecs = audio,
        hdrFormats = video.hdrFormats,
        maxWidth = video.maxWidth,
        maxHeight = video.maxHeight,
        maxAudioChannels = PlaybackDefaults.MAX_AUDIO_CHANNELS,
        maxBitrate = PlaybackDefaults.MAX_BITRATE,
        externalSubtitleFormats = TEXT_SUBTITLES,
        embeddedSubtitleFormats = TEXT_SUBTITLES + PICTURE_SUBTITLES + PGS,
        videoDecoders = video.videoDecoders,
        dolbyVisionProfile7 = video.dolbyVisionProfile7,
        hardwareVideo = hardware.takeIf { it != video },
    )
}

private fun List<MediaCodecInfo>.has(mime: String) = any { info ->
    info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
}

/** What [decoders] play of video. */
private fun videoCapabilities(decoders: List<MediaCodecInfo>): VideoCapabilities {
    fun has(mime: String) = decoders.has(mime)
    fun has(mime: String, profile: Int, level: Int) = decoders.any { info ->
        info.capabilitiesOrNull(mime)?.profileLevels?.any {
            it.profile == profile && it.level >= level
        } == true
    }
    fun multiInstance(mime: String) = decoders.any {
        (it.capabilitiesOrNull(mime)?.maxSupportedInstances ?: 0) > 1
    }
    fun decoder(mime: String, levels: Map<String, Int>): VideoDecoder {
        val (width, height) = decoders.maxSize(mime)
        return VideoDecoder(levels.keys, levels.filterValues { it > 0 }, width, height)
    }

    val video = VIDEO.filterValues(::has).keys
    // HDR: what the decoders take (HevcCodecCapabilities, "HDR formats": Auto). The screen is not
    // read, as in
    // jellyfin-androidtv.
    val level4 = CodecProfileLevel.HEVCMainTierLevel4
    val q = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
    val hevcMain10 = has(MimeTypes.VIDEO_H265, CodecProfileLevel.HEVCProfileMain10, level4)
    val hevcHdr10 = has(MimeTypes.VIDEO_H265, CodecProfileLevel.HEVCProfileMain10HDR10, level4)
    // Av1CodecCapabilities: AV1 profiles and levels exist from Android 10.
    val av1Hdr10 =
        q &&
            has(
                MimeTypes.VIDEO_AV1,
                CodecProfileLevel.AV1ProfileMain10HDR10,
                CodecProfileLevel.AV1Level5,
            )
    val hdr10Plus =
        q &&
            (has(MimeTypes.VIDEO_H265, CodecProfileLevel.HEVCProfileMain10HDR10Plus, level4) ||
                has(
                    MimeTypes.VIDEO_AV1,
                    CodecProfileLevel.AV1ProfileMain10HDR10Plus,
                    CodecProfileLevel.AV1Level5,
                ))
    val dolbyVision = has(MimeTypes.VIDEO_DOLBY_VISION)
    val hdr = buildSet {
        if (hevcHdr10 || av1Hdr10) add(HdrFormat.Hdr10)
        if (hdr10Plus) add(HdrFormat.Hdr10Plus)
        if (dolbyVision) add(HdrFormat.DolbyVision)
        // jellyfin-androidtv has no HLG rule: HLG is never left to the server.
        add(HdrFormat.Hlg)
    }
    // HevcCodecCapabilities.supportsHevcDolbyVisionEL, and KnownDefects: the Shield (model "SHIELD
    // Android TV")
    // plays profile 7 without reporting it, when it has Dolby Vision, HEVC Main 10 and HDR10.
    val profile7 =
        (has(
            MimeTypes.VIDEO_DOLBY_VISION,
            CodecProfileLevel.DolbyVisionProfileDvheDtb,
            CodecProfileLevel.DolbyVisionLevelHd24,
        ) && multiInstance(MimeTypes.VIDEO_H265)) ||
            (Build.MODEL == "SHIELD Android TV" && dolbyVision && hevcMain10 && hevcHdr10)

    // Profiles and levels as jellyfin-androidtv's codec profiles (deviceProfile.kt), in the
    // server's units.
    fun level(mime: String, profile: Int, map: List<Pair<Int, Int>>): Int {
        val reported =
            decoders.maxOfOrNull { info ->
                info
                    .capabilitiesOrNull(mime)
                    ?.profileLevels
                    ?.filter { it.profile == profile }
                    ?.maxOfOrNull { it.level } ?: 0
            } ?: 0
        return map.lastOrNull { reported >= it.first }?.second ?: 0
    }
    val videoDecoders = buildMap {
        if (has(MimeTypes.VIDEO_H264)) {
            val main = level(MimeTypes.VIDEO_H264, CodecProfileLevel.AVCProfileMain, AVC_LEVELS)
            val high10 =
                has(
                    MimeTypes.VIDEO_H264,
                    CodecProfileLevel.AVCProfileHigh10,
                    CodecProfileLevel.AVCLevel4,
                )
            val profiles = listOf("high", "main", "baseline", "constrained baseline")
            put(
                "h264",
                decoder(
                    MimeTypes.VIDEO_H264,
                    profiles.associateWith { main } +
                        if (high10)
                            mapOf(
                                "high 10" to
                                    level(
                                        MimeTypes.VIDEO_H264,
                                        CodecProfileLevel.AVCProfileHigh10,
                                        AVC_LEVELS,
                                    ),
                            )
                        else emptyMap(),
                ),
            )
        }
        if (has(MimeTypes.VIDEO_H265)) {
            val main =
                mapOf(
                    "main" to
                        level(MimeTypes.VIDEO_H265, CodecProfileLevel.HEVCProfileMain, HEVC_LEVELS),
                )
            put(
                "hevc",
                decoder(
                    MimeTypes.VIDEO_H265,
                    main +
                        if (hevcMain10)
                            mapOf(
                                "main 10" to
                                    level(
                                        MimeTypes.VIDEO_H265,
                                        CodecProfileLevel.HEVCProfileMain10,
                                        HEVC_LEVELS,
                                    ),
                            )
                        else emptyMap(),
                ),
            )
        }
        if (has(MimeTypes.VIDEO_AV1)) {
            val main10 =
                q &&
                    has(
                        MimeTypes.VIDEO_AV1,
                        CodecProfileLevel.AV1ProfileMain10,
                        CodecProfileLevel.AV1Level5,
                    )
            put(
                "av1",
                decoder(
                    MimeTypes.VIDEO_AV1,
                    mapOf("main" to 0) + if (main10) mapOf("main 10" to 0) else emptyMap(),
                ),
            )
        }
    }

    val sizes = listOf(MimeTypes.VIDEO_H264, MimeTypes.VIDEO_H265).map { decoders.maxSize(it) }
    return VideoCapabilities(
        videoCodecs = video,
        hdrFormats = hdr,
        maxWidth = sizes.maxOf { it.first }.takeIf { it > 0 } ?: 1920,
        maxHeight = sizes.maxOf { it.second }.takeIf { it > 0 } ?: 1080,
        videoDecoders = videoDecoders,
        dolbyVisionProfile7 = profile7,
    )
}

/**
 * The largest picture of [mime]'s decoders, hardware first (MediaCodecQuery.getMaxResolution); 0 ×
 * 0 without.
 */
private fun List<MediaCodecInfo>.maxSize(mime: String): Pair<Int, Int> {
    val sizes = mapNotNull { info ->
        info.capabilitiesOrNull(mime)?.videoCapabilities?.let {
            Triple(info.isSoftware, it.supportedWidths.upper, it.supportedHeights.upper)
        }
    }
    val best = sizes.filter { !it.first }.ifEmpty { sizes }
    return (best.maxOfOrNull { it.second } ?: 0) to (best.maxOfOrNull { it.third } ?: 0)
}

/** HEVC levels in the server's unit, level × 30 (HevcCodecCapabilities.LEVEL_MAP). */
private val HEVC_LEVELS =
    listOf(
        CodecProfileLevel.HEVCMainTierLevel1 to 30,
        CodecProfileLevel.HEVCMainTierLevel2 to 60,
        CodecProfileLevel.HEVCMainTierLevel21 to 63,
        CodecProfileLevel.HEVCMainTierLevel3 to 90,
        CodecProfileLevel.HEVCMainTierLevel31 to 93,
        CodecProfileLevel.HEVCMainTierLevel4 to 120,
        CodecProfileLevel.HEVCMainTierLevel41 to 123,
        CodecProfileLevel.HEVCMainTierLevel5 to 150,
        CodecProfileLevel.HEVCMainTierLevel51 to 153,
        CodecProfileLevel.HEVCMainTierLevel52 to 156,
        CodecProfileLevel.HEVCMainTierLevel6 to 180,
        CodecProfileLevel.HEVCMainTierLevel61 to 183,
        CodecProfileLevel.HEVCMainTierLevel62 to 186,
    )

/** H.264 levels in the server's unit, level × 10, 1b as 9 (AvcCodecCapabilities.LEVEL_MAP). */
private val AVC_LEVELS =
    listOf(
        CodecProfileLevel.AVCLevel1b to 9,
        CodecProfileLevel.AVCLevel1 to 10,
        CodecProfileLevel.AVCLevel11 to 11,
        CodecProfileLevel.AVCLevel12 to 12,
        CodecProfileLevel.AVCLevel13 to 13,
        CodecProfileLevel.AVCLevel2 to 20,
        CodecProfileLevel.AVCLevel21 to 21,
        CodecProfileLevel.AVCLevel22 to 22,
        CodecProfileLevel.AVCLevel3 to 30,
        CodecProfileLevel.AVCLevel31 to 31,
        CodecProfileLevel.AVCLevel32 to 32,
        CodecProfileLevel.AVCLevel4 to 40,
        CodecProfileLevel.AVCLevel41 to 41,
        CodecProfileLevel.AVCLevel42 to 42,
        CodecProfileLevel.AVCLevel5 to 50,
        CodecProfileLevel.AVCLevel51 to 51,
        CodecProfileLevel.AVCLevel52 to 52,
    )

private val MediaCodecInfo.isSoftware: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isSoftwareOnly

private fun MediaCodecInfo.capabilitiesOrNull(mime: String): MediaCodecInfo.CodecCapabilities? =
    if (supportedTypes.none { it.equals(mime, ignoreCase = true) }) null
    else
        try {
            getCapabilitiesForType(mime)
        } catch (_: IllegalArgumentException) {
            null
        }

/**
 * Passthrough to the sound system, as jellyfin-androidtv's isPassthroughAudioAvailable ("Auto" of
 * the four passthrough settings).
 */
private fun passthroughCheck(context: Context): (String) -> Boolean {
    val attributes =
        AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
    val capabilities =
        AudioCapabilities.getCapabilities(
            context,
            attributes,
            null,
            listOf(AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.CHANNEL_OUT_5POINT1),
        )
    return { mime ->
        val format =
            Format.Builder()
                .setSampleMimeType(mime)
                .setChannelCount(2)
                .setSampleRate(Format.NO_VALUE)
                .build()
        capabilities.isPassthroughPlaybackSupported(format, attributes)
    }
}
