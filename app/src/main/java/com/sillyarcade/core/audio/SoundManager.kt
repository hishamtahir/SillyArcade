package com.sillyarcade.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.asExecutor
import java.nio.ByteBuffer
import java.nio.ByteOrder

object SoundId {
    const val TAP = 1
    const val SUCCESS = 2
    const val FAIL = 3
    const val COUNTDOWN = 4
    const val GO = 5
    const val PERFECT = 6
    const val GREAT = 7
    const val GOOD = 8
    const val POP = 9
    const val WOBBLE = 10
    const val CRASH = 11
    const val UI_CLICK = 12
    const val SWOOSH = 13
    const val BELL = 14
}

class SoundManager(private val context: Context) {
    private var isMuted = false
    private val sampleRate = 44100

    fun play(soundId: Int, volume: Float = 1f) {
        if (isMuted) return
        CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            when (soundId) {
                SoundId.TAP -> playTone(880, 50, volume * 0.3f, waveType = WaveType.SINE)
                SoundId.SUCCESS -> playChord(listOf(1320, 1760, 2640), 150, volume * 0.4f)
                SoundId.FAIL -> playTone(220, 200, volume * 0.4f, waveType = WaveType.SAW)
                SoundId.COUNTDOWN -> playTone(660, 60, volume * 0.3f, waveType = WaveType.SQUARE)
                SoundId.GO -> playChord(listOf(1760, 2200, 2640), 200, volume * 0.5f)
                SoundId.PERFECT -> playArpeggio(listOf(1320, 1760, 2640, 3520), 300, volume * 0.4f)
                SoundId.GREAT -> playChord(listOf(1100, 1650, 2200), 250, volume * 0.4f)
                SoundId.GOOD -> playTone(880, 200, volume * 0.3f, waveType = WaveType.SINE)
                SoundId.POP -> playTone(1500, 40, volume * 0.5f, waveType = WaveType.SINE)
                SoundId.WOBBLE -> playWobble(volume * 0.3f)
                SoundId.CRASH -> playCrash(volume * 0.5f)
                SoundId.UI_CLICK -> playTone(1200, 30, volume * 0.2f, waveType = WaveType.SINE)
                SoundId.SWOOSH -> playSwoosh(volume * 0.3f)
                SoundId.BELL -> playBell(volume * 0.4f)
            }
        }
    }

    private enum class WaveType { SINE, SQUARE, SAW, TRIANGLE }

    private fun playTone(frequency: Int, durationMs: Int, volume: Float, waveType: WaveType = WaveType.SINE) {
        val buffer = generateToneBuffer(frequency, durationMs, volume, waveType)
        playBuffer(buffer)
    }

    private fun playChord(frequencies: List<Int>, durationMs: Int, volume: Float) {
        val buffer = generateChordBuffer(frequencies, durationMs, volume)
        playBuffer(buffer)
    }

    private fun playArpeggio(frequencies: List<Int>, totalDurationMs: Int, volume: Float) {
        val noteDuration = totalDurationMs / frequencies.size
        val buffers = frequencies.map { freq ->
            generateToneBuffer(freq, noteDuration, volume, WaveType.SINE)
        }
        val combined = combineBuffersSequential(buffers)
        playBuffer(combined)
    }

    private fun playWobble(volume: Float) {
        val buffer = generateWobbleBuffer(volume)
        playBuffer(buffer)
    }

    private fun playCrash(volume: Float) {
        val buffer = generateCrashBuffer(volume)
        playBuffer(buffer)
    }

    private fun playSwoosh(volume: Float) {
        val buffer = generateSwooshBuffer(volume)
        playBuffer(buffer)
    }

    private fun playBell(volume: Float) {
        val buffer = generateBellBuffer(volume)
        playBuffer(buffer)
    }

    private fun generateToneBuffer(frequency: Int, durationMs: Int, volume: Float, waveType: WaveType): ByteArray {
        val numSamples = sampleRate * durationMs / 1000
        val buffer = ByteBuffer.allocate(numSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val envelope = (1.0 - t / (durationMs / 1000.0)).coerceIn(0.0, 1.0)
            var sample = 0.0
            when (waveType) {
                WaveType.SINE -> sample = Math.sin(2 * Math.PI * frequency * t)
                WaveType.SQUARE -> sample = if (Math.sin(2 * Math.PI * frequency * t) > 0) 1.0 else -1.0
                WaveType.SAW -> sample = 2.0 * (t * frequency % 1.0) - 1.0
                WaveType.TRIANGLE -> sample = 2.0 * Math.abs(2.0 * (t * frequency % 1.0) - 1.0) - 1.0
            }
            sample *= envelope * envelope * volume
            buffer.putShort((sample * 32767).toInt().toShort())
        }
        return buffer.array()
    }

    private fun generateChordBuffer(frequencies: List<Int>, durationMs: Int, volume: Float): ByteArray {
        val numSamples = sampleRate * durationMs / 1000
        val buffer = ByteBuffer.allocate(numSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val envelope = (1.0 - t / (durationMs / 1000.0)).coerceIn(0.0, 1.0)
            var sample = 0.0
            for (freq in frequencies) {
                sample += Math.sin(2 * Math.PI * freq * t) / frequencies.size
            }
            sample *= envelope * envelope * volume
            buffer.putShort((sample * 32767).toInt().toShort())
        }
        return buffer.array()
    }

    private fun combineBuffersSequential(buffers: List<ByteArray>): ByteArray {
        val totalSamples = buffers.sumBy { it.size / 2 }
        val buffer = ByteBuffer.allocate(totalSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (b in buffers) {
            buffer.put(b)
        }
        return buffer.array()
    }

    private fun generateWobbleBuffer(volume: Float): ByteArray {
        val durationMs = 300
        val numSamples = sampleRate * durationMs / 1000
        val buffer = ByteBuffer.allocate(numSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val envelope = (1.0 - t / (durationMs / 1000.0)).coerceIn(0.0, 1.0)
            val freq = 400.0 + 200.0 * Math.sin(2 * Math.PI * 8 * t)
            val sample = Math.sin(2 * Math.PI * freq * t) * envelope * volume * 0.5
            buffer.putShort((sample * 32767).toInt().toShort())
        }
        return buffer.array()
    }

    private fun generateCrashBuffer(volume: Float): ByteArray {
        val durationMs = 500
        val numSamples = sampleRate * durationMs / 1000
        val buffer = ByteBuffer.allocate(numSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
        val random = java.util.Random()
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val envelope = Math.exp(-t * 8.0)
            val noise = (random.nextDouble() * 2 - 1) * envelope
            val tone = Math.sin(2 * Math.PI * 150 * t) * envelope * 0.3
            val sample = (noise + tone) * volume
            buffer.putShort((sample * 32767).toInt().toShort())
        }
        return buffer.array()
    }

    private fun generateSwooshBuffer(volume: Float): ByteArray {
        val durationMs = 200
        val numSamples = sampleRate * durationMs / 1000
        val buffer = ByteBuffer.allocate(numSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val progress = t / (durationMs / 1000.0)
            val freq = 2000.0 * (1.0 - progress) + 200.0 * progress
            val envelope = Math.sin(Math.PI * progress)
            val sample = Math.sin(2 * Math.PI * freq * t) * envelope * volume * 0.3
            buffer.putShort((sample * 32767).toInt().toShort())
        }
        return buffer.array()
    }

    private fun generateBellBuffer(volume: Float): ByteArray {
        val durationMs = 600
        val numSamples = sampleRate * durationMs / 1000
        val buffer = ByteBuffer.allocate(numSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
        val frequencies = listOf(2000, 2520, 3000, 4000)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val envelope = Math.exp(-t * 3.0)
            var sample = 0.0
            for (freq in frequencies) {
                sample += Math.sin(2 * Math.PI * freq * t) * envelope / frequencies.size
            }
            sample *= volume * 0.4
            buffer.putShort((sample * 32767).toInt().toShort())
        }
        return buffer.array()
    }

    private fun playBuffer(buffer: ByteArray) {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(buffer.size)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(buffer, 0, buffer.size)
        track.play()
        kotlinx.coroutines.Dispatchers.IO.asExecutor().execute {
            while (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                Thread.sleep(50)
            }
            track.release()
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
    }

    fun isMuted(): Boolean = isMuted
}

@Composable
fun rememberSoundManager(): SoundManager {
    val context = androidx.compose.ui.platform.LocalContext.current
    return remember { SoundManager(context) }
}