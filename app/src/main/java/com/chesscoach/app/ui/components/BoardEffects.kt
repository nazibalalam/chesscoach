package com.chesscoach.app.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Motion settings injected globally so animations can be toggled off cleanly. */
@Immutable
data class MotionPreferences(
    val moveAnimationsEnabled: Boolean = true,
    val ambientAnimationsEnabled: Boolean = true,
) {
    fun summaryLabel(): String = when {
        moveAnimationsEnabled && ambientAnimationsEnabled -> "Full"
        moveAnimationsEnabled -> "Moves only"
        ambientAnimationsEnabled -> "Ambient only"
        else -> "Off"
    }
}

/** Sound & haptic preferences injected globally across all interactive boards. */
@Immutable
data class SoundPreferences(
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
) {
    fun summaryLabel(): String = when {
        soundEnabled && hapticsEnabled -> "Sound & haptics on"
        soundEnabled -> "Sound on · Haptics off"
        hapticsEnabled -> "Muted · Haptics on"
        else -> "All off"
    }
}

val LocalMotionPreferences = staticCompositionLocalOf { MotionPreferences() }
val LocalSoundPreferences = staticCompositionLocalOf { SoundPreferences() }

/**
 * Ultra-lightweight offline synthesized chess sound effects (wood click, capture thud,
 * check ping, soft illegal knock). Uses short PCM buffers with zero bundled audio assets.
 */
object BoardSoundPlayer {
    enum class Kind { MOVE, CAPTURE, CHECK, ILLEGAL }

    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val pcmCache: Map<Kind, ShortArray> by lazy {
        mapOf(
            Kind.MOVE to synthClick(freqStart = 320.0, freqEnd = 140.0, durationMs = 55, decay = 55.0, gain = 0.42),
            Kind.CAPTURE to synthClick(freqStart = 210.0, freqEnd = 78.0, durationMs = 85, decay = 38.0, gain = 0.56),
            Kind.CHECK to synthDoublePing(freqA = 620.0, freqB = 880.0, durationMs = 110, gain = 0.36),
            Kind.ILLEGAL to synthClick(freqStart = 135.0, freqEnd = 90.0, durationMs = 70, decay = 42.0, gain = 0.38),
        )
    }

    fun play(kind: Kind, enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            runCatching {
                val samples = pcmCache[kind] ?: return@runCatching
                val byteCount = samples.size * 2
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
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteCount)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                val sleepMs = (samples.size * 1000L) / SAMPLE_RATE + 40L
                Thread.sleep(sleepMs)
                track.stop()
                track.release()
            }
        }
    }

    private fun synthClick(
        freqStart: Double,
        freqEnd: Double,
        durationMs: Int,
        decay: Double,
        gain: Double,
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = freqStart + (freqEnd - freqStart) * t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = exp(-t * decay * 0.12)
            val body = sin(phase) + 0.35 * sin(phase * 2.1)
            val sample = (body * env * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthDoublePing(freqA: Double, freqB: Double, durationMs: Int, gain: Double): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = if (t < 0.45) freqA else freqB
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val localT = if (t < 0.45) t / 0.45 else (t - 0.45) / 0.55
            val env = exp(-localT * 5.0)
            val sample = (sin(phase) * env * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }
}
