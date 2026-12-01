package com.example.media

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.model.MusicCatalog
import com.example.data.model.MusicTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class MusicSynthEngine {
    companion object {
        const val SAMPLE_RATE = 44100
    }

    private var playbackJob: Job? = null
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var currentVolume: Float = 0.75f

    fun updateVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        try {
            audioTrack?.setVolume(currentVolume)
        } catch (_: Exception) {
        }
    }

    fun startLivePlayback(scope: CoroutineScope, trackId: String, volume: Float) {
        stopLivePlayback()
        currentVolume = volume.coerceIn(0f, 1f)
        val track = MusicCatalog.findById(trackId)

        playbackJob = scope.launch(Dispatchers.Default) {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val player = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                return@launch
            }

            audioTrack = player
            try {
                player.setVolume(currentVolume)
                player.play()
                val chunkSamples = 2048
                val buffer = ShortArray(chunkSamples)
                var sampleCursor = 0L

                while (isActive) {
                    fillPcmBuffer(buffer, sampleCursor, track, 1.0f)
                    player.write(buffer, 0, buffer.size)
                    sampleCursor += chunkSamples
                }
            } catch (_: Exception) {
            } finally {
                try {
                    player.stop()
                    player.release()
                } catch (_: Exception) {
                }
                if (audioTrack === player) {
                    audioTrack = null
                }
            }
        }
    }

    fun stopLivePlayback() {
        playbackJob?.cancel()
        playbackJob = null
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null
    }

    fun generatePcmSamples(track: MusicTrack, durationSec: Double, volume: Float): ShortArray {
        val totalSamples = (durationSec * SAMPLE_RATE).toInt().coerceAtLeast(SAMPLE_RATE)
        val output = ShortArray(totalSamples)
        fillPcmBuffer(output, 0L, track, volume.coerceIn(0f, 1f))
        return output
    }

    private fun fillPcmBuffer(
        out: ShortArray,
        startSample: Long,
        track: MusicTrack,
        gain: Float
    ) {
        val beatSec = 60.0 / track.bpm.toDouble()
        val barSec = beatSec * 4.0
        val chordRoots = listOf(1.0, 0.8909, 0.7492, 0.8409) // I - VII/VI - IV - V atmospheric progression
        val offsets = track.chordOffsets

        for (i in out.indices) {
            val t = (startSample + i).toDouble() / SAMPLE_RATE.toDouble()
            val barIdx = (t / barSec).toInt()
            val barProgress = (t % barSec) / barSec
            val beatProgress = (t % beatSec) / beatSec
            val subStep = ((t / (beatSec / 2.0)).toInt()) % offsets.size

            val root = track.rootFreqHz * chordRoots[barIdx % chordRoots.size]

            // Warm pad chord (root + fifth + octave)
            val padEnv = 0.65 + 0.35 * sin(PI * barProgress)
            val pad = (
                sin(2.0 * PI * root * t) * 0.45 +
                    sin(2.0 * PI * root * 1.5 * t) * 0.28 +
                    sin(2.0 * PI * root * 0.5 * t) * 0.25
                ) * padEnv

            // Gentle arpeggio pluck every half-beat
            val arpFreq = root * 2.0 * offsets[subStep]
            val halfBeatT = t % (beatSec / 2.0)
            val arpEnv = exp(-halfBeatT * 7.5)
            val arp = sin(2.0 * PI * arpFreq * t) * arpEnv * 0.38

            // Soft low-end pulse on beat
            val kickEnv = exp(-beatProgress * 11.0)
            val kick = sin(2.0 * PI * (55.0 + 40.0 * kickEnv) * t) * kickEnv * 0.22

            val mixed = ((pad * 0.42 + arp * 0.42 + kick * 0.28) * gain).coerceIn(-0.95, 0.95)
            out[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
