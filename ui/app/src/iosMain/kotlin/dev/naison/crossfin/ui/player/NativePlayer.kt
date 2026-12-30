package dev.naison.crossfin.ui.player

import dev.naison.crossfin.core.PictureFit
import platform.Foundation.NSData
import platform.UIKit.UIView

/**
 * A video player of the device, which [IosPlayerEngine] drives. The Xcode project writes it in
 * Swift: this file is all the app knows of the player it uses. Call it from the main thread;
 * [listener] is called there too. Times are in seconds from the start of the video.
 */
interface NativePlayer {
    /** Shows the video, and over it the subtitles that are images. */
    val view: UIView

    var listener: NativePlayerListener?

    /** Where playback is; during a seek, where it goes. */
    val position: Double

    /**
     * The time of the image on screen as the file counts it, which the cues of a track of the file
     * are timed by. It differs from [position] during a seek, and in a file that does not start
     * at 0.
     */
    val cueTime: Double

    var fit: PictureFit

    /**
     * Opens [url], a file or an HLS playlist, at [start], and plays as soon as it can when [play].
     * [headers] go with every request. [audio]: the [NativeTrack.id] of the sound to start with,
     * when the file has it; else the player chooses.
     */
    fun open(url: String, headers: Map<String, String>, start: Double, play: Boolean, audio: Int?)

    fun play()

    fun pause()

    fun seek(position: Double)

    /** 1 is the normal speed. Back to 1 at the next [open]. */
    fun setSpeed(speed: Float)

    /** Switches to the audio track [id] of the file. */
    fun selectAudio(id: Int)

    /** Shows the subtitle track [id] of the file; null: no subtitles. */
    fun selectSubtitle(id: Int?)

    /**
     * Shows the subtitles of a file in [format] ("srt", "vtt", "ass" or "ssa") in place of the
     * others, once the video shows. [NativePlayerListener.onSubtitleFile] tells the result, unless
     * another choice or [open] came first.
     */
    fun showSubtitleFile(content: NSData, format: String)

    /** Stops playback and lets go of the stream; [open] can start again. */
    fun stop()
}

interface NativePlayerListener {
    fun onState(state: NativeState)

    /**
     * Playing or paused, as asked or as the system did (a call, headphones unplugged). Told once
     * the stream is open.
     */
    fun onPlaying(playing: Boolean)

    /** The tracks of the file opened, in its order. A playlist may list none. */
    fun onTracks(audio: List<NativeTrack>, subtitles: List<NativeTrack>)

    /** The text subtitles of the track or file shown that the player has read, sorted by start. */
    fun onCues(cues: List<NativeCue>)

    /** The file of [NativePlayer.showSubtitleFile] shows ([read]) or cannot be read. */
    fun onSubtitleFile(read: Boolean)

    /** Playback failed and stopped. */
    fun onError(error: NativeError)
}

enum class NativeState {
    /** Opening, seeking or waiting for data. */
    Loading,

    /** Waiting for data from a server that no longer answers; the player asks again by itself. */
    Stalled,

    /** Showing the video, playing or paused. */
    Ready,
    Ended,
}

enum class NativeError {
    /** The server could not be reached: connection failed or timed out. */
    Unreachable,

    /** The sound cannot be played; the video can. */
    Sound,
    Other,
}

/**
 * A track of the file. [id]: the number of its stream in the file, every stream counted
 * from 0. [codec]: a name FFmpeg gives its format, such as "eac3", "dca" or "srt". [language]: as
 * the file writes it. [channels]: 0 for subtitles.
 */
data class NativeTrack(val id: Int, val codec: String, val language: String?, val channels: Int)

/**
 * A text subtitle shown from [start] to [end]. [alignment]: where the file puts it, as the number
 * pad of a keyboard (1 bottom left, 2 bottom centre, 9 top right). [x], [y]: the point of the
 * screen it is aligned on, 0 to 1 from the top left; null when the file gives none.
 */
data class NativeCue(
    val start: Double,
    val end: Double,
    val text: String,
    val alignment: Int,
    val x: Double?,
    val y: Double?,
)

/**
 * What the players of the device play, with the names of
 * [dev.naison.crossfin.core.PlayerCapabilities]. [subtitleFiles]: text formats read from a separate
 * file; [subtitleStreams]: formats read inside the video file; [playlistContainer]: the container
 * of the parts of an HLS playlist, "ts" or "mp4".
 */
data class NativeFormats(
    val containers: List<String>,
    val playlistContainer: String,
    val videoCodecs: List<String>,
    val audioCodecs: List<String>,
    val subtitleFiles: List<String>,
    val subtitleStreams: List<String>,
    val hdr10: Boolean,
    val hlg: Boolean,
    val dolbyVision: Boolean,
)

/** Makes the players of the device. Written in Swift, as [NativePlayer]. */
interface NativePlayers {
    val formats: NativeFormats

    /** A new player for each player screen. */
    fun create(): NativePlayer
}
