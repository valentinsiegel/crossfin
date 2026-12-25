@file:OptIn(UnstableApi::class)

package dev.naison.crossfin.ui.player

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer

/**
 * When the sound format changes, opens the new output only once the old one is closed. Media3
 * 1.11.1 closes it later on another thread (AudioTrackAudioOutput.releaseAudioTrackAsync) and opens
 * the new one meanwhile: on the Shield, AC3 opened while TrueHD still holds the HDMI output is sent
 * around the Dolby processing.
 */
internal class WaitingRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean,
    ): AudioSink {
        val outputs = AudioTrackAudioOutputProvider.Builder(context).build()
        val sink =
            DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                .setAudioOutputProvider(outputs)
                .build()
        return object : ForwardingAudioSink(sink) {
            private var mime: String? = null
            private var openAt = 0L

            override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
                val new = audioSinkConfig.format.sampleMimeType
                if (mime != null && new != mime) openAt = SystemClock.elapsedRealtime() + WAIT_MS
                mime = new
                super.configure(audioSinkConfig)
            }

            private fun waiting(): Boolean {
                if (
                    openAt != 0L &&
                        SystemClock.elapsedRealtime() >= openAt &&
                        !outputs.hasPendingReleases()
                )
                    openAt = 0
                return openAt != 0L
            }

            // False: not taken, the renderer gives the same buffer again.
            override fun handleBuffer(
                buffer: ByteBuffer,
                presentationTimeUs: Long,
                encodedAccessUnitCount: Int,
            ): Boolean =
                !waiting() && super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)

            // True while waiting: the player does not go through its loading state.
            override fun hasPendingData(): Boolean = openAt != 0L || super.hasPendingData()
        }
    }
}

/**
 * 20 ms until Media3 releases the output, then Android 11 closes it on a thread of its own
 * (AudioPolicyService): 4 ms after the release was too soon on the Shield.
 */
private const val WAIT_MS = 150L
